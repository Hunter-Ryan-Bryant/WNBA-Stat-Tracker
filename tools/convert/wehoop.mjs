#!/usr/bin/env node
// Converts WNBA box scores published by the wehoop project (sportsdataverse, source: ESPN,
// licensed CC BY 4.0) into the app's canonical CSV format (docs/data-format.md).
//
//   node tools/convert/wehoop.mjs [--seasons 2022-2026] [--refresh] [--out backend/data]
//
// What it does, per season:
//   1. Downloads player box scores, team box scores and the schedule (cached in .cache/), plus
//      rosters for player bios.
//   2. Keeps regular-season games only, minus games that don't count toward stats or standings:
//      the Commissioner's Cup final and the All-Star game.
//   3. Sums each player's games with each team into stints (a traded player has one per team,
//      numbered by first appearance), and derives team records from the team box scores.
//   4. Cross-checks everything (player points add up to team points, made <= attempted, ...) and
//      fails loudly rather than writing data the importer would reject or that looks wrong.
//
// Player slugs are permanent (they're in public URLs), so the ESPN-id-to-slug mapping is kept
// in player-ids.csv and only ever appended to. Team conferences live in wnba-teams.csv.

import { existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const ROOT = join(HERE, '..', '..');
const CACHE = join(HERE, '.cache');
const RELEASES = 'https://github.com/sportsdataverse/sportsdataverse-data/releases/download';
const LEAGUE = 'wnba';
const CONFERENCES = { EAST: 'Eastern Conference', WEST: 'Western Conference' };
const POSITIONS = new Set(['G', 'F', 'C', 'G-F', 'F-G', 'F-C', 'C-F']);
const EXCLUDED_GAMES = [/commissioner'?s cup championship/i, /all-star/i];
const REGULAR_SEASON = '2';
const ROSTER_SEASONS = [2024, 2025, 2026];

// ---------------------------------------------------------------------------------- arguments

function parseArgs(argv) {
  const args = { seasons: [2022, 2023, 2024, 2025, 2026], refresh: false, out: join(ROOT, 'backend', 'data') };
  for (let i = 0; i < argv.length; i++) {
    const arg = argv[i];
    if (arg === '--refresh') {
      args.refresh = true;
    } else if (arg === '--seasons') {
      const [from, to = from] = argv[++i].split('-').map(Number);
      args.seasons = Array.from({ length: to - from + 1 }, (_, k) => from + k);
    } else if (arg === '--out') {
      args.out = join(process.cwd(), argv[++i]);
    } else {
      throw new Error(`Unknown argument ${arg}`);
    }
  }
  return args;
}

// ---------------------------------------------------------------------------------------- CSV

/** RFC 4180 parser: quoted fields, doubled quotes, CRLF or LF. Returns objects keyed by header. */
export function parseCsv(text) {
  const rows = [];
  let row = [];
  let field = '';
  let quoted = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (quoted) {
      if (c === '"' && text[i + 1] === '"') {
        field += '"';
        i++;
      } else if (c === '"') {
        quoted = false;
      } else {
        field += c;
      }
    } else if (c === '"') {
      quoted = true;
    } else if (c === ',') {
      row.push(field);
      field = '';
    } else if (c === '\n' || c === '\r') {
      if (c === '\r' && text[i + 1] === '\n') i++;
      row.push(field);
      rows.push(row);
      row = [];
      field = '';
    } else {
      field += c;
    }
  }
  if (field !== '' || row.length > 0) {
    row.push(field);
    rows.push(row);
  }
  const [header = [], ...body] = rows.filter((r) => r.length > 1 || r[0] !== '');
  const names = header.map((h) => h.replace(/^﻿/, '').trim());
  return body.map((values) => Object.fromEntries(names.map((name, k) => [name, values[k] ?? ''])));
}

function toCsv(columns, rows) {
  const cell = (value) => {
    const text = value === null || value === undefined ? '' : String(value);
    return /[",\n\r]/.test(text) ? `"${text.replaceAll('"', '""')}"` : text;
  };
  return [columns.join(','), ...rows.map((row) => columns.map((c) => cell(row[c])).join(','))].join('\n') + '\n';
}

function readCsv(path) {
  return parseCsv(readFileSync(path, 'utf8'));
}

// ---------------------------------------------------------------------------------- downloads

async function cached(tag, file, refresh) {
  const path = join(CACHE, file);
  if (refresh || !existsSync(path)) {
    mkdirSync(CACHE, { recursive: true });
    const response = await fetch(`${RELEASES}/${tag}/${file}`);
    if (!response.ok) {
      throw new Error(`Download failed (${response.status}): ${tag}/${file}`);
    }
    writeFileSync(path, Buffer.from(await response.arrayBuffer()));
    console.log(`  downloaded ${file}`);
  }
  return path;
}

// ------------------------------------------------------------------------------------ helpers

const isTrue = (value) => String(value).trim().toLowerCase() === 'true';
const number = (value) => {
  const n = Number(value);
  return value === '' || value === 'NA' || Number.isNaN(n) ? null : n;
};

/** "A'ja Wilson" → "aja-wilson"; accents folded, punctuation dropped. */
export function slugify(name) {
  return name
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .replace(/['’.]/g, '')
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '');
}

/** `5' 11"` → 71. */
export function parseHeight(text) {
  const match = /^(\d+)'\s*(\d+)?/.exec(text ?? '');
  if (!match) return null;
  const inches = Number(match[1]) * 12 + Number(match[2] ?? 0);
  return inches >= 48 && inches <= 100 ? inches : null;
}

class Problems {
  list = [];
  add(message) {
    this.list.push(message);
  }
  throwIfAny(context) {
    if (this.list.length > 0) {
      const shown = this.list.slice(0, 25).map((p) => `  - ${p}`).join('\n');
      const more = this.list.length > 25 ? `\n  ... and ${this.list.length - 25} more` : '';
      throw new Error(`${context}: ${this.list.length} problem(s)\n${shown}${more}`);
    }
  }
}

// ------------------------------------------------------------------------------ reference data

function loadTeams() {
  const byCode = new Map();
  for (const row of readCsv(join(HERE, 'wnba-teams.csv'))) {
    const team = { code: row.team, city: row.city, name: row.name, conference: row.conference };
    if (!CONFERENCES[team.conference]) throw new Error(`wnba-teams.csv: unknown conference ${team.conference}`);
    for (const code of [row.team, ...row.aliases.split('|').filter(Boolean)]) {
      byCode.set(code, team);
    }
  }
  return byCode;
}

class PlayerIds {
  constructor(path) {
    this.path = path;
    this.slugByEspnId = new Map();
    if (existsSync(path)) {
      for (const row of readCsv(path)) this.slugByEspnId.set(row.espn_id, row.player_id);
    }
    this.taken = new Set(this.slugByEspnId.values());
    this.added = 0;
  }
  slugFor(espnId, name) {
    let slug = this.slugByEspnId.get(espnId);
    if (!slug) {
      const base = slugify(name) || `player-${espnId}`;
      slug = base;
      for (let n = 2; this.taken.has(slug); n++) slug = `${base}-${n}`;
      this.slugByEspnId.set(espnId, slug);
      this.taken.add(slug);
      this.added++;
    }
    return slug;
  }
  save() {
    const rows = [...this.slugByEspnId].map(([espn_id, player_id]) => ({ espn_id, player_id }));
    rows.sort((a, b) => Number(a.espn_id) - Number(b.espn_id));
    writeFileSync(this.path, toCsv(['espn_id', 'player_id'], rows));
  }
}

/** Bio fields by ESPN id, from every roster file (the newest season wins). */
async function loadBios(refresh) {
  const bios = new Map();
  for (const season of ROSTER_SEASONS) {
    const path = await cached('espn_wnba_rosters', `rosters_${season}.csv`, refresh);
    for (const row of readCsv(path)) {
      bios.set(row.athlete_id, {
        first_name: row.first_name || null,
        last_name: row.last_name || null,
        height_in: parseHeight(row.height),
        birth_date: /^\d{4}-\d{2}-\d{2}/.test(row.date_of_birth) ? row.date_of_birth.slice(0, 10) : null,
        country: row.birth_place_country || null,
      });
    }
  }
  return bios;
}

// ------------------------------------------------------------------------------------- season

async function convertSeason(season, { teams, ids, bios, refresh, out }) {
  const schedule = readCsv(await cached('espn_wnba_schedules', `wnba_schedule_${season}.csv`, refresh));
  const teamBox = readCsv(await cached('espn_wnba_team_boxscores', `team_box_${season}.csv`, refresh));
  const playerBox = readCsv(await cached('espn_wnba_player_boxscores', `player_box_${season}.csv`, refresh));
  const problems = new Problems();
  const canonical = (code) => teams.get(code)?.code ?? null;

  // Games that count: regular season, both teams real, not a Cup final or All-Star game.
  const skipped = [];
  const excluded = new Set();
  for (const game of schedule) {
    if (game.season_type !== REGULAR_SEASON) continue;
    const special = EXCLUDED_GAMES.some((pattern) => pattern.test(game.notes_headline));
    const unknownTeam = !canonical(game.home_abbreviation) || !canonical(game.away_abbreviation);
    if (special || unknownTeam) {
      excluded.add(game.game_id);
      skipped.push(`${game.game_date} ${game.away_abbreviation}@${game.home_abbreviation} (${game.notes_headline || 'unknown team'})`);
    }
  }
  const counts = (row) => row.season_type === REGULAR_SEASON && !excluded.has(row.game_id);

  // Team records, and team points per game for the cross-check.
  const records = new Map();
  const teamPoints = new Map();
  const rowsPerGame = new Map();
  for (const row of teamBox.filter(counts)) {
    const code = canonical(row.team_abbreviation);
    if (!code) {
      problems.add(`team box: unknown team ${row.team_abbreviation} in game ${row.game_id}`);
      continue;
    }
    const record = records.get(code) ?? { wins: 0, losses: 0 };
    isTrue(row.team_winner) ? record.wins++ : record.losses++;
    records.set(code, record);
    teamPoints.set(`${row.game_id}:${code}`, number(row.team_score));
    rowsPerGame.set(row.game_id, (rowsPerGame.get(row.game_id) ?? 0) + 1);
  }
  for (const [game, rows] of rowsPerGame) {
    if (rows !== 2) problems.add(`team box: game ${game} has ${rows} team rows`);
  }
  const scheduled = schedule.filter((g) => g.season_type === REGULAR_SEASON && !excluded.has(g.game_id)).length;
  if (rowsPerGame.size < scheduled - 2) {
    problems.add(`only ${rowsPerGame.size} of ${scheduled} scheduled games have box scores: data looks incomplete`);
  }

  // Stints: one per player per team, summed over the games they actually played.
  const stints = new Map();
  const names = new Map();
  const playerPoints = new Map();
  for (const row of playerBox.filter(counts)) {
    const minutes = number(row.minutes);
    if (isTrue(row.did_not_play) || minutes === null) continue;
    const code = canonical(row.team_abbreviation);
    if (!code) {
      problems.add(`player box: unknown team ${row.team_abbreviation} for ${row.athlete_display_name}`);
      continue;
    }
    names.set(row.athlete_id, row.athlete_display_name);
    const key = `${row.athlete_id}:${code}`;
    const stint = stints.get(key) ?? {
      espnId: row.athlete_id,
      team: code,
      firstGame: row.game_date,
      positions: new Map(),
      g: 0, gs: 0, min: 0, pts: 0, oreb: 0, dreb: 0, ast: 0, stl: 0, blk: 0, tov: 0, pf: 0,
      fgm: 0, fga: 0, fg3m: 0, fg3a: 0, ftm: 0, fta: 0,
    };
    const stat = (column) => number(row[column]) ?? 0;
    stint.g += 1;
    stint.gs += isTrue(row.starter) ? 1 : 0;
    stint.min += minutes;
    stint.pts += stat('points');
    stint.oreb += stat('offensive_rebounds');
    stint.dreb += stat('defensive_rebounds');
    stint.ast += stat('assists');
    stint.stl += stat('steals');
    stint.blk += stat('blocks');
    stint.tov += stat('turnovers');
    stint.pf += stat('fouls');
    stint.fgm += stat('field_goals_made');
    stint.fga += stat('field_goals_attempted');
    stint.fg3m += stat('three_point_field_goals_made');
    stint.fg3a += stat('three_point_field_goals_attempted');
    stint.ftm += stat('free_throws_made');
    stint.fta += stat('free_throws_attempted');
    if (row.game_date < stint.firstGame) stint.firstGame = row.game_date;
    const position = row.athlete_position_abbreviation;
    stint.positions.set(position, (stint.positions.get(position) ?? 0) + 1);
    stints.set(key, stint);
    const gameKey = `${row.game_id}:${code}`;
    playerPoints.set(gameKey, (playerPoints.get(gameKey) ?? 0) + stat('points'));
  }

  // Cross-check: every team's player points add up to its score.
  for (const [gameKey, points] of teamPoints) {
    const sum = playerPoints.get(gameKey) ?? 0;
    if (points !== sum) problems.add(`points mismatch in ${gameKey}: team ${points}, players ${sum}`);
  }

  // Number each player's stints by first appearance, and check what the importer will check.
  const byPlayer = new Map();
  for (const stint of stints.values()) {
    byPlayer.set(stint.espnId, [...(byPlayer.get(stint.espnId) ?? []), stint]);
  }
  const statRows = [];
  const playerRows = [];
  for (const [espnId, playerStints] of byPlayer) {
    const slug = ids.slugFor(espnId, names.get(espnId));
    playerStints.sort((a, b) => a.firstGame.localeCompare(b.firstGame));
    playerStints.forEach((s, index) => {
      const [position] = [...s.positions].sort((a, b) => b[1] - a[1])[0] ?? [];
      const row = {
        player_id: slug,
        team: s.team,
        stint: index + 1,
        position: POSITIONS.has(position) ? position : '',
        g: s.g, gs: s.gs, min: s.min, pts: s.pts, oreb: s.oreb, dreb: s.dreb, ast: s.ast, stl: s.stl,
        blk: s.blk, tov: s.tov, pf: s.pf, fgm: s.fgm, fga: s.fga, fg3m: s.fg3m, fg3a: s.fg3a,
        ftm: s.ftm, fta: s.fta,
      };
      const who = `${slug} (${s.team})`;
      if (row.fgm > row.fga || row.fg3m > row.fg3a || row.ftm > row.fta) problems.add(`${who}: made > attempted`);
      if (row.fg3m > row.fgm || row.fg3a > row.fga) problems.add(`${who}: threes exceed field goals`);
      if (row.pts !== 2 * row.fgm + row.fg3m + row.ftm) problems.add(`${who}: points don't match makes`);
      if (row.gs > row.g || row.min > 65 * row.g) problems.add(`${who}: games or minutes out of range`);
      statRows.push(row);
    });
    playerRows.push({ player_id: slug, display_name: names.get(espnId), ...(bios.get(espnId) ?? {}) });
  }
  problems.throwIfAny(`${season}`);

  // Teams that played this season, with records and conferences.
  const teamRows = [...records].map(([code, record]) => {
    const team = teams.get(code);
    return { team: code, city: team.city, name: team.name, conference: team.conference, ...record };
  });
  const gamesPerTeam = Math.max(...teamRows.map((t) => t.wins + t.losses));

  const dir = join(out, LEAGUE, 'seasons', String(season));
  rmSync(dir, { recursive: true, force: true });
  mkdirSync(dir, { recursive: true });
  const byKey = (...keys) => (a, b) => {
    for (const key of keys) {
      const order = String(a[key]).localeCompare(String(b[key]), 'en', { numeric: true });
      if (order !== 0) return order;
    }
    return 0;
  };
  writeFileSync(join(dir, 'season.csv'), toCsv(['label', 'start_year', 'games_scheduled_regular'], [
    { label: season, start_year: season, games_scheduled_regular: gamesPerTeam },
  ]));
  writeFileSync(join(dir, 'teams.csv'), toCsv(['team', 'city', 'name', 'conference', 'wins', 'losses'], teamRows.sort(byKey('team'))));
  writeFileSync(join(dir, 'players.csv'), toCsv(
    ['player_id', 'display_name', 'first_name', 'last_name', 'height_in', 'birth_date', 'country'],
    playerRows.sort(byKey('player_id')),
  ));
  writeFileSync(join(dir, 'player_stats.csv'), toCsv(
    ['player_id', 'team', 'stint', 'position', 'g', 'gs', 'min', 'pts', 'oreb', 'dreb', 'ast', 'stl', 'blk', 'tov', 'pf', 'fgm', 'fga', 'fg3m', 'fg3a', 'ftm', 'fta'],
    statRows.sort(byKey('player_id', 'stint')),
  ));

  const traded = [...byPlayer.values()].filter((s) => s.length > 1).length;
  const withBio = playerRows.filter((p) => p.height_in || p.birth_date).length;
  const wins = teamRows.map((t) => t.wins);
  console.log(
    `${season}: ${rowsPerGame.size} games, ${teamRows.length} teams (${gamesPerTeam} games each), ` +
      `${playerRows.length} players (${traded} traded, ${withBio} with bios), ${statRows.length} stints, ` +
      `wins ${Math.min(...wins)}–${Math.max(...wins)}`,
  );
  for (const game of skipped) console.log(`  skipped ${game}`);
}

// --------------------------------------------------------------------------------------- main

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const teams = loadTeams();
  const ids = new PlayerIds(join(HERE, 'player-ids.csv'));
  const bios = await loadBios(args.refresh);

  for (const season of args.seasons) {
    await convertSeason(season, { teams, ids, bios, refresh: args.refresh, out: args.out });
  }

  mkdirSync(join(args.out, LEAGUE), { recursive: true });
  writeFileSync(join(args.out, 'leagues.csv'), toCsv(
    ['code', 'name', 'sport', 'country', 'season_types', 'is_default', 'attribution', 'attribution_url'],
    [{
      code: LEAGUE,
      name: 'WNBA',
      sport: 'basketball',
      country: 'USA',
      season_types: 'REGULAR',
      is_default: 'true',
      attribution: 'Stats from ESPN via the wehoop project (CC BY 4.0)',
      attribution_url: 'https://github.com/sportsdataverse/wehoop-wnba-data',
    }],
  ));
  writeFileSync(join(args.out, LEAGUE, 'conferences.csv'), toCsv(
    ['code', 'name'],
    Object.entries(CONFERENCES).map(([code, name]) => ({ code, name })),
  ));
  ids.save();
  console.log(`Wrote ${relative(ROOT, args.out)} (${ids.added} new player ids)`);
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  main().catch((error) => {
    console.error(error.message);
    process.exit(1);
  });
}
