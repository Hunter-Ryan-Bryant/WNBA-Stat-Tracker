import { keepPreviousData, queryOptions } from '@tanstack/react-query';
import { api, unwrap } from './client';
import type { PlayerSearchQuery, StatsQuery } from './types';

/**
 * Query definitions, one per endpoint. Keys start with the resource and include every parameter,
 * so each distinct request is cached separately.
 */
export const queries = {
  leagues: () =>
    queryOptions({
      queryKey: ['leagues'],
      queryFn: ({ signal }) => unwrap(api.GET('/api/v1/leagues', { signal })),
      staleTime: Infinity,
    }),

  seasons: (league: string) =>
    queryOptions({
      queryKey: ['seasons', league],
      queryFn: ({ signal }) =>
        unwrap(api.GET('/api/v1/leagues/{league}/seasons', { params: { path: { league } }, signal })),
      staleTime: Infinity,
    }),

  fields: (league: string) =>
    queryOptions({
      queryKey: ['fields', league],
      queryFn: ({ signal }) =>
        unwrap(api.GET('/api/v1/leagues/{league}/stats/fields', { params: { path: { league } }, signal })),
      staleTime: Infinity,
    }),

  stats: (league: string, query: StatsQuery) =>
    queryOptions({
      queryKey: ['stats', league, query],
      queryFn: ({ signal }) =>
        unwrap(
          api.GET('/api/v1/leagues/{league}/stats/players', { params: { path: { league }, query }, signal }),
        ),
      placeholderData: keepPreviousData,
    }),

  leaders: (league: string, season?: string) =>
    queryOptions({
      queryKey: ['leaders', league, season ?? null],
      queryFn: ({ signal }) =>
        unwrap(
          api.GET('/api/v1/leagues/{league}/stats/leaders', {
            params: { path: { league }, query: { season, limit: 5 } },
            signal,
          }),
        ),
    }),

  standings: (league: string, season?: string) =>
    queryOptions({
      queryKey: ['standings', league, season ?? null],
      queryFn: ({ signal }) =>
        unwrap(
          api.GET('/api/v1/leagues/{league}/standings', {
            params: { path: { league }, query: { season } },
            signal,
          }),
        ),
    }),

  teams: (league: string, season?: string) =>
    queryOptions({
      queryKey: ['teams', league, season ?? null],
      queryFn: ({ signal }) =>
        unwrap(
          api.GET('/api/v1/leagues/{league}/teams', {
            params: { path: { league }, query: { season } },
            signal,
          }),
        ),
    }),

  team: (league: string, team: string, season?: string) =>
    queryOptions({
      queryKey: ['team', league, team, season ?? null],
      queryFn: ({ signal }) =>
        unwrap(
          api.GET('/api/v1/leagues/{league}/teams/{team}', {
            params: { path: { league, team }, query: { season } },
            signal,
          }),
        ),
    }),

  roster: (league: string, team: string, season?: string) =>
    queryOptions({
      queryKey: ['roster', league, team, season ?? null],
      queryFn: ({ signal }) =>
        unwrap(
          api.GET('/api/v1/leagues/{league}/teams/{team}/roster', {
            params: { path: { league, team }, query: { season } },
            signal,
          }),
        ),
    }),

  teamHistory: (league: string, team: string) =>
    queryOptions({
      queryKey: ['teamHistory', league, team],
      queryFn: ({ signal }) =>
        unwrap(
          api.GET('/api/v1/leagues/{league}/teams/{team}/history', {
            params: { path: { league, team } },
            signal,
          }),
        ),
    }),

  /** `season` is a season label, 'career', or undefined for the latest season. */
  compare: (league: string, players: string[], season?: string) =>
    queryOptions({
      queryKey: ['compare', league, players, season ?? null],
      queryFn: ({ signal }) =>
        unwrap(
          api.GET('/api/v1/leagues/{league}/compare', {
            params: { path: { league }, query: { players, season } },
            signal,
          }),
        ),
      placeholderData: keepPreviousData,
    }),

  playerSearch: (query: PlayerSearchQuery) =>
    queryOptions({
      queryKey: ['players', query],
      queryFn: ({ signal }) => unwrap(api.GET('/api/v1/players', { params: { query }, signal })),
      placeholderData: keepPreviousData,
    }),

  player: (slug: string) =>
    queryOptions({
      queryKey: ['player', slug],
      queryFn: ({ signal }) =>
        unwrap(api.GET('/api/v1/players/{slug}', { params: { path: { slug } }, signal })),
    }),
};
