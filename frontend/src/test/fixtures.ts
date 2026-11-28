import type {
  Comparison,
  League,
  Leaders,
  PlayerDetail,
  PlayerPage,
  RankedStatLine,
  Season,
  Standings,
  StatField,
  StatFields,
  StatsPage,
  StatLine,
  StatValues,
  TeamDetail,
  TeamSeasonSummary,
  TeamSummary,
} from '../api/types';

export function league(overrides: Partial<League> = {}): League {
  return {
    code: 'wnba',
    name: 'WNBA',
    sport: 'basketball',
    sportName: 'Basketball',
    country: 'USA',
    defaultLeague: true,
    seasonTypes: ['REGULAR'],
    latestSeason: '2025',
    coverage: { fromSeason: '2023', toSeason: '2025' },
    attribution: 'Stats from Example Source (CC BY 4.0)',
    attributionUrl: 'https://example.org/data',
    ...overrides,
  };
}

export function field(
  key: string,
  abbreviation: string,
  kind: StatField['kind'],
  label = abbreviation,
): StatField {
  return { key, label, abbreviation, kind, group: 'general', sortable: true, higherIsBetter: true };
}

export const basketballFields: StatFields = {
  sport: 'basketball',
  sportName: 'Basketball',
  defaultSort: 'ppg',
  leaderStats: ['ppg', 'rpg'],
  positions: ['G', 'F', 'C'],
  fields: [
    field('games', 'GP', 'COUNT', 'Games played'),
    field('mpg', 'MPG', 'PER_GAME', 'Minutes per game'),
    field('ppg', 'PPG', 'PER_GAME', 'Points per game'),
    field('rpg', 'RPG', 'PER_GAME', 'Rebounds per game'),
    field('points', 'PTS', 'COUNT', 'Points'),
    field('fg3_pct', '3P%', 'PERCENTAGE', 'Three-point percentage'),
  ],
  standingsColumns: [field('wins', 'W', 'COUNT', 'Wins'), field('losses', 'L', 'COUNT', 'Losses')],
};

/** A made-up second sport: nothing in the shared UI may assume basketball. */
export const fakeballFields: StatFields = {
  sport: 'fakeball',
  sportName: 'Fakeball',
  defaultSort: 'goals',
  leaderStats: ['goals'],
  positions: ['KEEPER', 'STRIKER'],
  fields: [
    field('appearances', 'APP', 'COUNT', 'Appearances'),
    field('goals', 'GLS', 'COUNT', 'Goals'),
    field('accuracy', 'ACC', 'PERCENTAGE', 'Shot accuracy'),
  ],
  standingsColumns: [field('points', 'PTS', 'COUNT', 'Points')],
};

export function rankedLine(rank: number, slug: string, name: string, stats: StatValues): RankedStatLine {
  return {
    rank,
    player: { slug, name },
    season: '2025',
    teams: ['HBR'],
    position: 'G',
    seasonsPlayed: null,
    stats,
  };
}

export function statsPage(content: RankedStatLine[], overrides: Partial<StatsPage> = {}): StatsPage {
  return {
    league: 'wnba',
    season: '2025',
    seasonType: 'REGULAR',
    scope: 'SEASON',
    team: null,
    sort: 'ppg',
    direction: 'desc',
    qualifier: 'at least 50% of team games played',
    content,
    page: 0,
    size: 25,
    totalElements: content.length,
    totalPages: 1,
    ...overrides,
  };
}

export const seasons: Season[] = [
  { label: '2025', startYear: 2025, gamesScheduledRegular: 44, latest: true },
  { label: '2024', startYear: 2024, gamesScheduledRegular: 40, latest: false },
];

export const leaders: Leaders = {
  league: 'wnba',
  season: '2025',
  seasonType: 'REGULAR',
  boards: [
    {
      field: field('ppg', 'PPG', 'PER_GAME', 'Points per game'),
      qualifier: 'at least 50% of team games played',
      leaders: [rankedLine(1, 'wren-castellanos', 'Wren Castellanos', { ppg: 17.6 })],
    },
  ],
};

export const standings: Standings = {
  league: 'wnba',
  season: '2025',
  seasonType: 'REGULAR',
  columns: basketballFields.standingsColumns,
  groups: [
    {
      code: 'EAST',
      name: 'Eastern Conference',
      rows: [
        {
          rank: 1,
          team: { abbreviation: 'HBR', city: 'Harbor City', name: 'Hurricanes' },
          values: { wins: 31, losses: 13 },
        },
      ],
    },
  ],
};

const line = (games: number, ppg: number): StatValues => ({
  games,
  mpg: 30,
  ppg,
  rpg: 3,
  points: games * ppg,
  fg3_pct: 0.35,
});

/** A player traded mid-2024 (two stints) who has played three seasons. */
export const tradedPlayer: PlayerDetail = {
  slug: 'jordan-abernathy',
  displayName: 'Jordan Abernathy',
  firstName: 'Jordan',
  lastName: 'Abernathy',
  heightInches: 71,
  birthDate: '1999-09-05',
  college: 'Northern Plains',
  country: null,
  leagues: [
    {
      league: 'wnba',
      leagueName: 'WNBA',
      sport: 'basketball',
      seasonType: 'REGULAR',
      coverage: { fromSeason: '2023', toSeason: '2025' },
      seasons: [
        {
          season: '2023',
          teams: ['HBR'],
          position: 'G',
          stats: line(40, 12),
          stints: [{ team: 'HBR', position: 'G', stats: line(40, 12) }],
        },
        {
          season: '2024',
          teams: ['HBR', 'MVS'],
          position: 'G',
          stats: line(37, 12.4),
          stints: [
            { team: 'HBR', position: 'G', stats: line(19, 15.6) },
            { team: 'MVS', position: 'G', stats: line(18, 8.9) },
          ],
        },
        {
          season: '2025',
          teams: ['MVS'],
          position: 'G',
          stats: line(39, 13),
          stints: [{ team: 'MVS', position: 'G', stats: line(39, 13) }],
        },
      ],
      career: {
        player: { slug: 'jordan-abernathy', name: 'Jordan Abernathy' },
        season: null,
        teams: ['HBR', 'MVS'],
        position: null,
        seasonsPlayed: 3,
        stats: line(116, 12.4),
      },
    },
  ],
};

export const playerPage: PlayerPage = {
  content: [
    { slug: 'blake-beaumont', displayName: 'Blake Beaumont', leagues: ['testbb', 'wnba'] },
    { slug: 'jordan-abernathy', displayName: 'Jordan Abernathy', leagues: ['wnba'] },
  ],
  page: 0,
  size: 30,
  totalElements: 2,
  totalPages: 1,
};

export const teams: TeamSummary[] = [
  {
    abbreviation: 'HBR',
    city: 'Harbor City',
    name: 'Hurricanes',
    fullName: 'Harbor City Hurricanes',
    conference: 'EAST',
    conferenceName: 'Eastern Conference',
    wins: 31,
    losses: 13,
    ties: null,
  },
  {
    abbreviation: 'MVS',
    city: 'Mesa Vista',
    name: 'Suns',
    fullName: 'Mesa Vista Suns',
    conference: 'WEST',
    conferenceName: 'Western Conference',
    wins: 23,
    losses: 21,
    ties: null,
  },
];

export const teamDetail: TeamDetail = {
  abbreviation: 'HBR',
  city: 'Harbor City',
  name: 'Hurricanes',
  fullName: 'Harbor City Hurricanes',
  season: '2025',
  seasonType: 'REGULAR',
  conference: 'EAST',
  conferenceName: 'Eastern Conference',
  wins: 31,
  losses: 13,
  ties: null,
  standing: { groupCode: 'EAST', groupName: 'Eastern Conference', rank: 2, values: { wins: 31, losses: 13 } },
};

export function statLine(
  slug: string,
  name: string,
  stats: StatValues,
  season: string | null = '2025',
): StatLine {
  return { player: { slug, name }, season, teams: ['HBR'], position: 'G', seasonsPlayed: null, stats };
}

/** Deliberately not in points order: the page sorts it. */
export const roster: StatLine[] = [
  statLine('avery-reyes', 'Avery Reyes', {
    games: 40,
    mpg: 30.4,
    ppg: 10.3,
    rpg: 2.2,
    points: 412,
    fg3_pct: 0.355,
  }),
  statLine('casey-okonkwo', 'Casey Okonkwo', {
    games: 42,
    mpg: 30.2,
    ppg: 14.9,
    rpg: 7.7,
    points: 626,
    fg3_pct: 0.324,
  }),
  statLine('dana-yarborough', 'Dana Yarborough', {
    games: 44,
    mpg: 16.7,
    ppg: 6,
    rpg: 4.5,
    points: 264,
    fg3_pct: null,
  }),
];

export const teamHistory: TeamSeasonSummary[] = [
  {
    season: '2025',
    conference: 'EAST',
    conferenceName: 'Eastern Conference',
    wins: 31,
    losses: 13,
    ties: null,
  },
  {
    season: '2024',
    conference: 'EAST',
    conferenceName: 'Eastern Conference',
    wins: 24,
    losses: 16,
    ties: null,
  },
  {
    season: '2023',
    conference: 'EAST',
    conferenceName: 'Eastern Conference',
    wins: 26,
    losses: 14,
    ties: null,
  },
];

/** Compared players by slug. Hayden Nakamura missed 2024, so their line is null. */
export const comparedPlayers: Record<string, Comparison['players'][number]> = {
  'jordan-abernathy': {
    player: { slug: 'jordan-abernathy', name: 'Jordan Abernathy' },
    line: statLine(
      'jordan-abernathy',
      'Jordan Abernathy',
      { games: 37, mpg: 27.6, ppg: 12.4, rpg: 2.4, points: 459, fg3_pct: 0.381 },
      '2024',
    ),
    trend: [
      { season: '2023', values: { ppg: 12, rpg: 2.8 } },
      { season: '2024', values: { ppg: 12.4, rpg: 2.4 } },
    ],
  },
  'hayden-nakamura': {
    player: { slug: 'hayden-nakamura', name: 'Hayden Nakamura' },
    line: null,
    trend: [{ season: '2023', values: { ppg: 11.5, rpg: 4.1 } }],
  },
  'emerson-sorensen': {
    player: { slug: 'emerson-sorensen', name: 'Emerson Sorensen' },
    line: statLine(
      'emerson-sorensen',
      'Emerson Sorensen',
      { games: 35, mpg: 12.7, ppg: 3.6, rpg: 2.5, points: 126, fg3_pct: null },
      '2024',
    ),
    trend: [
      { season: '2023', values: { ppg: 5.2, rpg: 3 } },
      { season: '2024', values: { ppg: 3.6, rpg: 2.5 } },
    ],
  },
  'blake-beaumont': {
    player: { slug: 'blake-beaumont', name: 'Blake Beaumont' },
    line: statLine(
      'blake-beaumont',
      'Blake Beaumont',
      { games: 34, mpg: 30.4, ppg: 14.6, rpg: 2.7, points: 496, fg3_pct: 0.354 },
      '2024',
    ),
    trend: [{ season: '2024', values: { ppg: 14.6, rpg: 2.7 } }],
  },
};

export function comparison(slugs: string[], season: string): Comparison {
  return {
    league: 'wnba',
    season,
    seasonType: 'REGULAR',
    coverage: { fromSeason: '2023', toSeason: '2025' },
    fields: basketballFields.fields,
    players: slugs.flatMap((slug) => comparedPlayers[slug] ?? []),
  };
}
