import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import {
  basketballFields,
  comparedPlayers,
  comparison,
  leaders,
  league,
  playerPage,
  rankedLine,
  seasons,
  standings,
  statsPage,
  teamDetail,
  teamHistory,
  teams,
  roster,
  tradedPlayer,
} from './fixtures';

const notFound = (resource: string, key: string) =>
  HttpResponse.json(
    {
      status: 404,
      title: 'Resource not found',
      detail: `${resource.charAt(0).toUpperCase()}${resource.slice(1)} '${key}' was not found`,
      resource,
      key,
    },
    { status: 404 },
  );

/** The API base the client uses under jsdom (window.location.origin). */
export const API = `${window.location.origin}/api/v1`;

/** A happy-path API: one basketball league with a few players. Tests override per case. */
export const handlers = [
  http.get(`${API}/leagues`, () => HttpResponse.json([league()])),
  http.get(`${API}/leagues/:league/stats/fields`, () => HttpResponse.json(basketballFields)),
  http.get(`${API}/leagues/:league/seasons`, () => HttpResponse.json(seasons)),
  http.get(`${API}/leagues/:league/teams`, () => HttpResponse.json(teams)),
  http.get(`${API}/leagues/:league/teams/:team`, ({ params }) =>
    params.team === 'HBR' ? HttpResponse.json(teamDetail) : notFound('team', String(params.team)),
  ),
  http.get(`${API}/leagues/:league/teams/:team/roster`, () => HttpResponse.json(roster)),
  http.get(`${API}/leagues/:league/teams/:team/history`, () => HttpResponse.json(teamHistory)),
  http.get(`${API}/leagues/:league/compare`, ({ request }) => {
    const params = new URL(request.url).searchParams;
    const slugs = params.getAll('players').flatMap((value) => value.split(','));
    const missing = slugs.filter((slug) => !(slug in comparedPlayers));
    if (missing.length > 0) {
      return notFound('player', missing.join(', '));
    }
    return HttpResponse.json(comparison(slugs, params.get('season') ?? '2025'));
  }),
  http.get(`${API}/leagues/:league/stats/leaders`, () => HttpResponse.json(leaders)),
  http.get(`${API}/leagues/:league/standings`, () => HttpResponse.json(standings)),
  http.get(`${API}/leagues/:league/stats/players`, () =>
    HttpResponse.json(
      statsPage([
        rankedLine(1, 'wren-castellanos', 'Wren Castellanos', {
          games: 38,
          ppg: 17.6,
          rpg: 7.9,
          fg3_pct: 0.381,
        }),
        rankedLine(2, 'harper-drummond', 'Harper Drummond', {
          games: 41,
          ppg: 16.7,
          rpg: 3.6,
          fg3_pct: null,
        }),
      ]),
    ),
  ),
  http.get(`${API}/players`, () => HttpResponse.json(playerPage)),
  http.get(`${API}/players/:slug`, ({ params }) =>
    params.slug === tradedPlayer.slug
      ? HttpResponse.json(tradedPlayer)
      : HttpResponse.json(
          {
            status: 404,
            title: 'Resource not found',
            detail: `Player '${String(params.slug)}' was not found`,
          },
          { status: 404 },
        ),
  ),
];

export const server = setupServer(...handlers);
