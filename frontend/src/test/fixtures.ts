import type {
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
  StatValues,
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
