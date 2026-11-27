import type { components, paths } from './schema';

type Schemas = components['schemas'];

export type League = Schemas['LeagueResponse'];
export type Season = Schemas['SeasonResponse'];
export type Coverage = Schemas['Coverage'];
export type StatField = Schemas['StatFieldDescriptor'];
export type StatKind = StatField['kind'];
export type StatFields = Schemas['StatFields'];
export type StatLine = Schemas['StatLine'];
export type RankedStatLine = Schemas['RankedStatLine'];
export type StatsPage = Schemas['StatsPage'];
export type Leaders = Schemas['Leaders'];
export type LeaderBoard = Schemas['LeaderBoard'];
export type Standings = Schemas['Standings'];
export type TeamSummary = Schemas['TeamSummary'];
export type PlayerSummary = Schemas['PlayerSummary'];
export type PlayerDetail = Schemas['PlayerDetail'];
export type PlayerLeague = Schemas['PlayerLeague'];
export type PlayerSeason = Schemas['PlayerSeason'];
export type PlayerPage = Schemas['PageResponsePlayerSummary'];
export type Comparison = Schemas['Comparison'];
export type TeamDetail = Schemas['TeamDetail'];
export type TeamSeasonSummary = Schemas['TeamSeasonSummary'];

/** Stat key to value, as every stat-bearing response carries it. Null means "undefined" (e.g. 0/0). */
export type StatValues = Record<string, number | null>;

export type StatsQuery = NonNullable<
  paths['/api/v1/leagues/{league}/stats/players']['get']['parameters']['query']
>;
export type PlayerSearchQuery = NonNullable<paths['/api/v1/players']['get']['parameters']['query']>;
