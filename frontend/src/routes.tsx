import type { RouteObject } from 'react-router';
import { AppLayout } from './app/AppLayout';
import { DefaultLeagueRedirect } from './app/DefaultLeagueRedirect';
import { NotFound } from './app/NotFound';
import { RouteError } from './app/RouteError';
import { Loading } from './components/states';
import { LeagueLayout } from './league/LeagueLayout';
import { HomePage } from './pages/HomePage';
import { PlayersPage } from './pages/PlayersPage';
import { StandingsPage } from './pages/StandingsPage';
import { StatsPage } from './pages/StatsPage';
import { TeamsPage } from './pages/TeamsPage';

/**
 * League-scoped pages live under /:league (leagues own their teams, seasons and stats); players
 * are global, so /players sits beside it. Pages with charts (player, team, compare) are
 * code-split, so the charting library only loads when one is opened.
 */
export const routes: RouteObject[] = [
  {
    path: '/',
    element: <AppLayout />,
    errorElement: <RouteError />,
    // Shown while a lazy route (the player page) loads on a fresh visit.
    hydrateFallbackElement: <Loading />,
    children: [
      { index: true, element: <DefaultLeagueRedirect /> },
      { path: 'players', element: <PlayersPage /> },
      {
        path: 'players/:slug',
        lazy: async () => ({ Component: (await import('./pages/PlayerPage')).PlayerPage }),
      },
      {
        path: ':league',
        element: <LeagueLayout />,
        children: [
          { index: true, element: <HomePage /> },
          { path: 'stats', element: <StatsPage /> },
          { path: 'teams', element: <TeamsPage /> },
          {
            path: 'teams/:team',
            lazy: async () => ({ Component: (await import('./pages/TeamPage')).TeamPage }),
          },
          { path: 'standings', element: <StandingsPage /> },
          {
            path: 'compare',
            lazy: async () => ({ Component: (await import('./pages/ComparePage')).ComparePage }),
          },
        ],
      },
      { path: '*', element: <NotFound /> },
    ],
  },
];
