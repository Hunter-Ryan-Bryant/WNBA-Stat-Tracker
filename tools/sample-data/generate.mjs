#!/usr/bin/env node
// Generates the FICTIONAL sample dataset in backend/sample-data/ (canonical CSV format v1).
//
// Every team, player and number here is made up. The data exists to exercise the importer and
// the stats views in development and tests, including the awkward cases real data contains:
//   - a player traded mid-season (two stints in one season)
//   - a player who misses a whole season (gap in career history)
//   - an expansion team that joins in the last season
//   - a center who never attempts a three (0 3PA -> NULL 3P%)
//   - a player who appears on a roster with 0 games (NULL per-game averages)
//   - blank optional bio fields and blank games-started values
//   - a second league (testbb) that shares one player with the main league (global identity)
//
// Deterministic: a fixed seed means re-running produces byte-identical files.
// Usage: node tools/sample-data/generate.mjs

import { mkdirSync, writeFileSync, rmSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const OUT = join(ROOT, 'backend', 'sample-data');

// ---------------------------------------------------------------------------------------------
// Deterministic RNG (mulberry32)
// ---------------------------------------------------------------------------------------------
function rng(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = rng(20251126);
const between = (lo, hi) => lo + (hi - lo) * rand();
const intBetween = (lo, hi) => Math.floor(between(lo, hi + 1));

// ---------------------------------------------------------------------------------------------
// CSV helpers
// ---------------------------------------------------------------------------------------------
function cell(value) {
  if (value === null || value === undefined) return '';
  const s = String(value);
  return /[",\n]/.test(s) ? `"${s.replaceAll('"', '""')}"` : s;
}
function writeCsv(relativePath, header, rows) {
  const path = join(OUT, relativePath);
  mkdirSync(dirname(path), { recursive: true });
  const lines = [header.join(','), ...rows.map((r) => header.map((h) => cell(r[h])).join(','))];
  writeFileSync(path, lines.join('\n') + '\n', 'utf8');
}

// ---------------------------------------------------------------------------------------------
// League definitions (all fictional)
// ---------------------------------------------------------------------------------------------
const SEASONS = [
  { label: '2023', startYear: 2023, games: 40 },
  { label: '2024', startYear: 2024, games: 40 },
  { label: '2025', startYear: 2025, games: 44 },
];

const TEAMS = [
  { team: 'HBR', city: 'Harbor City', name: 'Hurricanes', conference: 'EAST', strength: 0.62 },
  { team: 'RVR', city: 'Riverton', name: 'Rapids', conference: 'EAST', strength: 0.48 },
  { team: 'NGC', city: 'Northgate', name: 'Comets', conference: 'EAST', strength: 0.41 },
  { team: 'MVS', city: 'Mesa Vista', name: 'Suns', conference: 'WEST', strength: 0.66 },
  { team: 'CFO', city: 'Cedar Falls', name: 'Owls', conference: 'WEST', strength: 0.52 },
  { team: 'PHL', city: 'Pine Hollow', name: 'Lumberjacks', conference: 'WEST', strength: 0.31 },
  // Expansion team: first season is 2025.
  { team: 'BSW', city: 'Bayshore', name: 'Waves', conference: 'EAST', strength: 0.35, firstSeason: '2025' },
];

const FIRST = ['Avery', 'Jordan', 'Casey', 'Dana', 'Riley', 'Morgan', 'Taylor', 'Quinn', 'Harper', 'Rowan',
  'Sage', 'Emerson', 'Blake', 'Reese', 'Skyler', 'Kendall', 'Logan', 'Peyton', 'Hayden', 'Marlowe',
  'Sloane', 'Tatum', 'Wren', 'Lennox', 'Shiloh', 'Arden', 'Ellis', 'Finley', 'Greer', 'Indigo'];
const LAST = ['Brooks', 'Ellington', 'Morgan', 'Reyes', 'Okafor', 'Lindqvist', 'Haddad', 'Castellanos',
  'Whitfield', 'Nakamura', 'Abernathy', 'Delacroix', 'Fairbanks', 'Gallagher', 'Ishikawa', 'Kowalczyk',
  'Montgomery', 'Okonkwo', 'Pemberton', 'Quintero', 'Sorensen', 'Thibodeaux', 'Valentine', 'Wexford',
  'Yarborough', 'Zielinski', 'Achterberg', 'Beaumont', 'Calloway', 'Drummond'];
const COLLEGES = ['Lakeshore State', 'Northern Plains', 'Coastal Tech', 'Highland University',
  'Riverbend College', 'Summit A&M', null];
const COUNTRIES = ['USA', 'USA', 'USA', 'Canada', 'Australia', 'Spain', 'Nigeria', null];

// Per-36-minute production by archetype.
const ARCHETYPES = {
  G: { pts: 17, fga: 14, fg3aShare: 0.45, fg3pct: 0.36, fgpct: 0.43, fta: 3.5, ftpct: 0.85, oreb: 0.6, dreb: 3.0, ast: 5.5, stl: 1.4, blk: 0.2, tov: 2.6, pf: 2.2 },
  F: { pts: 15, fga: 12, fg3aShare: 0.30, fg3pct: 0.34, fgpct: 0.46, fta: 3.8, ftpct: 0.78, oreb: 1.8, dreb: 5.2, ast: 2.6, stl: 1.1, blk: 0.7, tov: 2.0, pf: 2.8 },
  C: { pts: 14, fga: 10, fg3aShare: 0.00, fg3pct: 0.00, fgpct: 0.54, fta: 4.2, ftpct: 0.70, oreb: 3.0, dreb: 7.0, ast: 1.6, stl: 0.8, blk: 1.8, tov: 2.1, pf: 3.3 },
};
const POSITIONS_BY_ARCHETYPE = { G: ['G', 'G', 'G-F'], F: ['F', 'F', 'F-G', 'F-C'], C: ['C', 'C-F'] };

// ---------------------------------------------------------------------------------------------
// Players
// ---------------------------------------------------------------------------------------------
const players = [];
let nameIndex = 0;
function makePlayer(archetype, overrides = {}) {
  // 7 is coprime with 30, so each lap through FIRST pairs every first name with a new last name;
  // the lap offset keeps later laps from repeating earlier pairs.
  const lap = Math.floor(nameIndex / FIRST.length);
  const first = FIRST[nameIndex % FIRST.length];
  const last = LAST[(nameIndex * 7 + 3 + lap) % LAST.length];
  nameIndex++;
  const slug = `${first}-${last}`.toLowerCase();
  if (players.some((p) => p.player_id === slug)) throw new Error(`duplicate slug ${slug}`);
  const heights = { G: [67, 72], F: [72, 76], C: [76, 80] };
  const birthYear = intBetween(1993, 2003);
  const player = {
    player_id: slug,
    first_name: first,
    last_name: last,
    display_name: `${first} ${last}`,
    height_in: intBetween(...heights[archetype]),
    birth_date: `${birthYear}-${String(intBetween(1, 12)).padStart(2, '0')}-${String(intBetween(1, 28)).padStart(2, '0')}`,
    college: COLLEGES[intBetween(0, COLLEGES.length - 1)],
    country: COUNTRIES[intBetween(0, COUNTRIES.length - 1)],
    archetype,
    position: POSITIONS_BY_ARCHETYPE[archetype][intBetween(0, POSITIONS_BY_ARCHETYPE[archetype].length - 1)],
    talent: between(0.55, 1.25),
    ...overrides,
  };
  players.push(player);
  return player;
}

// Rosters: 4 players per original team (G, G, F, C), 3 for the expansion team.
const rosters = {};
for (const t of TEAMS) {
  const shape = t.firstSeason ? ['G', 'F', 'C'] : ['G', 'G', 'F', 'C'];
  rosters[t.team] = shape.map((a) => makePlayer(a));
}

// Named edge cases (slugs referenced in tests).
const traded = rosters.HBR[1];        // traded HBR -> MVS during 2024
const gapYear = rosters.CFO[2];       // misses all of 2024
const noThrees = rosters.NGC[3];      // a center: never attempts a three
const sharedPlayer = rosters.MVS[0];  // also plays in the testbb league
const dnp = makePlayer('F', { college: null, country: null, height_in: null, birth_date: null });
rosters.RVR.push(dnp);                // on the 2025 roster with 0 games played

// ---------------------------------------------------------------------------------------------
// Stat generation
// ---------------------------------------------------------------------------------------------
function statLine(player, games, mpg) {
  const a = ARCHETYPES[player.archetype];
  const minutes = Math.round(games * mpg * 10) / 10;
  const scale = (minutes / 36) * player.talent;
  const jitter = () => between(0.85, 1.15);

  const fga = Math.round(a.fga * scale * jitter());
  const fg3a = Math.min(fga, Math.round(fga * a.fg3aShare * jitter()));
  const fg3m = Math.min(fg3a, Math.round(fg3a * a.fg3pct * jitter()));
  const twoA = fga - fg3a;
  const twoM = Math.min(twoA, Math.round(twoA * (a.fgpct + 0.06) * jitter()));
  const fgm = twoM + fg3m;
  const fta = Math.round(a.fta * scale * jitter());
  const ftm = Math.min(fta, Math.round(fta * a.ftpct * jitter()));
  return {
    min: minutes.toFixed(1),
    pts: 2 * fgm + fg3m + ftm,
    oreb: Math.round(a.oreb * scale * jitter()),
    dreb: Math.round(a.dreb * scale * jitter()),
    ast: Math.round(a.ast * scale * jitter()),
    stl: Math.round(a.stl * scale * jitter()),
    blk: Math.round(a.blk * scale * jitter()),
    tov: Math.round(a.tov * scale * jitter()),
    pf: Math.round(a.pf * scale * jitter()),
    fgm, fga, fg3m, fg3a, ftm, fta,
  };
}

const ZERO_LINE = { min: '0.0', pts: 0, oreb: 0, dreb: 0, ast: 0, stl: 0, blk: 0, tov: 0, pf: 0, fgm: 0, fga: 0, fg3m: 0, fg3a: 0, ftm: 0, fta: 0 };

function records(teams, gamesPerTeam) {
  // Wins proportional to strength (with noise), adjusted so league wins == league losses.
  const totalWins = (teams.length * gamesPerTeam) / 2;
  const weights = teams.map((t) => Math.max(0.1, t.strength + between(-0.08, 0.08)));
  const sum = weights.reduce((x, y) => x + y, 0);
  const wins = weights.map((w) => Math.min(gamesPerTeam, Math.round((w / sum) * totalWins)));
  let diff = totalWins - wins.reduce((x, y) => x + y, 0);
  for (let i = 0; diff !== 0; i = (i + 1) % wins.length) {
    const step = Math.sign(diff);
    if (wins[i] + step >= 0 && wins[i] + step <= gamesPerTeam) {
      wins[i] += step;
      diff -= step;
    }
  }
  return teams.map((t, i) => ({ team: t.team, wins: wins[i], losses: gamesPerTeam - wins[i] }));
}

// ---------------------------------------------------------------------------------------------
// Write the WNBA-shaped sample league
// ---------------------------------------------------------------------------------------------
rmSync(OUT, { recursive: true, force: true });

writeCsv('leagues.csv', ['code', 'name', 'sport', 'country', 'season_types', 'is_default'], [
  { code: 'wnba', name: 'WNBA (sample data)', sport: 'basketball', country: 'USA', season_types: 'REGULAR', is_default: 'true' },
  { code: 'testbb', name: 'Test Basketball League', sport: 'basketball', country: 'USA', season_types: 'REGULAR', is_default: 'false' },
]);
writeCsv('wnba/conferences.csv', ['code', 'name'], [
  { code: 'EAST', name: 'Eastern Conference' },
  { code: 'WEST', name: 'Western Conference' },
]);

const bioColumns = ['player_id', 'first_name', 'last_name', 'display_name', 'height_in', 'birth_date', 'college', 'country'];
const statColumns = ['player_id', 'team', 'stint', 'position', 'g', 'gs', 'min', 'pts', 'oreb', 'dreb', 'ast', 'stl', 'blk', 'tov', 'pf', 'fgm', 'fga', 'fg3m', 'fg3a', 'ftm', 'fta'];

for (const season of SEASONS) {
  const dir = `wnba/seasons/${season.label}`;
  const teams = TEAMS.filter((t) => !t.firstSeason || t.firstSeason <= season.label);
  writeCsv(`${dir}/season.csv`, ['label', 'start_year', 'games_scheduled_regular'], [
    { label: season.label, start_year: season.startYear, games_scheduled_regular: season.games },
  ]);
  const recs = records(teams, season.games);
  writeCsv(`${dir}/teams.csv`, ['team', 'city', 'name', 'conference', 'wins', 'losses'],
    teams.map((t) => ({ ...t, ...recs.find((r) => r.team === t.team) })));

  const seasonPlayers = new Map();
  const stats = [];
  for (const t of teams) {
    for (const p of rosters[t.team]) {
      if (p === gapYear && season.label === '2024') continue;
      if (p === dnp && season.label !== '2025') continue;
      seasonPlayers.set(p.player_id, p);

      if (p === dnp) {
        stats.push({ player_id: p.player_id, team: t.team, stint: 1, position: p.position, g: 0, gs: 0, ...ZERO_LINE });
        continue;
      }
      if (p === traded && season.label === '2024') {
        const g1 = 19, g2 = 18;
        stats.push({ player_id: p.player_id, team: 'HBR', stint: 1, position: p.position, g: g1, gs: g1, ...statLine(p, g1, 31) });
        stats.push({ player_id: p.player_id, team: 'MVS', stint: 2, position: p.position, g: g2, gs: 6, ...statLine(p, g2, 24) });
        continue;
      }
      // After the trade, the player stays with MVS.
      const team = p === traded && season.label === '2025' ? 'MVS' : t.team;
      const games = Math.max(1, season.games - intBetween(0, 8));
      const starter = rosters[t.team].indexOf(p) < 3;
      const mpg = starter ? between(26, 34) : between(12, 22);
      const gs = rand() < 0.15 ? null : (starter ? games - intBetween(0, 3) : intBetween(0, 5));
      stats.push({ player_id: p.player_id, team, stint: 1, position: p.position, g: games, gs, ...statLine(p, games, mpg) });
    }
  }
  writeCsv(`${dir}/players.csv`, bioColumns, [...seasonPlayers.values()]);
  writeCsv(`${dir}/player_stats.csv`, statColumns, stats);
}

// ---------------------------------------------------------------------------------------------
// A second tiny league: no conferences, one season, shares a player with the main league.
// ---------------------------------------------------------------------------------------------
{
  const dir = 'testbb/seasons/2025';
  const tbTeams = [
    { team: 'ALP', city: 'Alpine', name: 'Test Climbers', wins: 6, losses: 4 },
    { team: 'BTA', city: 'Beta', name: 'Test Builders', wins: 4, losses: 6 },
  ];
  const tbPlayers = [sharedPlayer, makePlayer('G'), makePlayer('F'), makePlayer('C')];
  writeCsv(`${dir}/season.csv`, ['label', 'start_year', 'games_scheduled_regular'], [
    { label: '2025', start_year: 2025, games_scheduled_regular: 10 },
  ]);
  writeCsv(`${dir}/teams.csv`, ['team', 'city', 'name', 'wins', 'losses'], tbTeams);
  writeCsv(`${dir}/players.csv`, bioColumns, tbPlayers.map((p, i) => (i === 0
    ? { player_id: p.player_id, display_name: p.display_name } // bio blanks must not erase main-league bio
    : p)));
  writeCsv(`${dir}/player_stats.csv`, statColumns, tbPlayers.map((p, i) => {
    const g = 10 - i;
    return { player_id: p.player_id, team: i % 2 === 0 ? 'ALP' : 'BTA', stint: 1, position: p.position, g, gs: g, ...statLine(p, g, 30) };
  }));
}

writeFileSync(join(OUT, 'README.md'), `# Sample data (fictional)

Generated by \`node tools/sample-data/generate.mjs\`. **Every team, player and number is made up.**
It is used by the \`dev\` profile and by the backend tests, and is never packaged into the app.

Edge cases it contains, by slug:

| Case | Slug | Details |
|------|------|---------|
| Traded mid-season | \`${traded.player_id}\` | 2024: stint 1 HBR, stint 2 MVS; stays with MVS in 2025 |
| Missed a season | \`${gapYear.player_id}\` | plays 2023 and 2025, not 2024 |
| Never shoots threes | \`${noThrees.player_id}\` | 0 3PA every season, so 3P% is undefined |
| Zero games | \`${dnp.player_id}\` | 2025 RVR roster, 0 games; blank bio fields |
| Shared across leagues | \`${sharedPlayer.player_id}\` | wnba and testbb (testbb bio is blank, so the wnba bio is kept) |
| Expansion team | \`BSW\` | first season 2025 |

Format: see [docs/data-format.md](../../docs/data-format.md).
`, 'utf8');

console.log(`Wrote sample data to ${OUT}`);
console.log({ traded: traded.player_id, gapYear: gapYear.player_id, noThrees: noThrees.player_id, dnp: dnp.player_id, shared: sharedPlayer.player_id });
