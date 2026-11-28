import { useQuery } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { NavLink, Outlet, useLocation, useNavigate, useParams } from 'react-router';
import { queries } from '../api/queries';
import type { League } from '../api/types';
import { ApiWakeBanner } from '../components/ApiWakeBanner';

/**
 * The league the nav links point at: the current route's, else the default league. A route's
 * league is used before the league list loads, so the header doesn't change shape (and push the
 * page down) once it arrives; an unknown code gets the not-found page anyway.
 */
function useActiveLeague(leagues: League[] | undefined): string | undefined {
  const { league } = useParams();
  if (league && (!leagues || leagues.some((candidate) => candidate.code === league))) {
    return league;
  }
  return leagues?.find((candidate) => candidate.defaultLeague)?.code ?? leagues?.[0]?.code;
}

export function AppLayout() {
  const leagues = useQuery(queries.leagues());
  const active = useActiveLeague(leagues.data);
  const activeLeague = leagues.data?.find((league) => league.code === active);

  return (
    <div className="flex min-h-screen flex-col">
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:absolute focus:top-2 focus:left-2 focus:z-50 focus:rounded focus:bg-card focus:px-3 focus:py-2"
      >
        Skip to content
      </a>
      <ApiWakeBanner />
      <header className="border-b border-line bg-card">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
          <NavLink to={active ? `/${active}` : '/'} className="flex items-center gap-2 font-bold">
            <img src="/favicon.svg" alt="" className="size-6" />
            WNBA Stats
          </NavLink>
          <nav
            aria-label="Main"
            className="-mx-3 flex flex-1 basis-full flex-wrap gap-1 text-sm sm:mx-0 sm:basis-auto"
          >
            {active && (
              <>
                <MainLink to={`/${active}`} end>
                  Home
                </MainLink>
                <MainLink to={`/${active}/stats`}>Stats</MainLink>
                <MainLink to={`/${active}/teams`}>Teams</MainLink>
                <MainLink to={`/${active}/standings`}>Standings</MainLink>
                <MainLink to={`/${active}/compare`}>Compare</MainLink>
              </>
            )}
            <MainLink to="/players">Players</MainLink>
          </nav>
          {leagues.data && leagues.data.length > 1 && active && (
            <LeagueSwitcher leagues={leagues.data} active={active} />
          )}
        </div>
      </header>
      <main id="main" className="mx-auto min-h-svh w-full max-w-6xl flex-1 px-4 py-6">
        <Outlet />
      </main>
      <footer className="space-y-1 border-t border-line py-6 text-center text-xs text-muted">
        {activeLeague?.attribution && (
          <p>
            {activeLeague.attributionUrl ? (
              <a href={activeLeague.attributionUrl} className="underline hover:text-ink">
                {activeLeague.attribution}
              </a>
            ) : (
              activeLeague.attribution
            )}
          </p>
        )}
        <p>
          Built with Spring Boot, PostgreSQL and React ·{' '}
          <a
            href="https://github.com/Hunter-Ryan-Bryant/WNBA-Stat-Tracker"
            className="underline hover:text-ink"
          >
            Source on GitHub
          </a>
        </p>
      </footer>
    </div>
  );
}

function MainLink({ to, end, children }: { to: string; end?: boolean; children: ReactNode }) {
  return (
    <NavLink
      to={to}
      end={end}
      className={({ isActive }) =>
        `rounded-md px-3 py-1.5 ${isActive ? 'bg-accent-soft font-medium text-accent' : 'text-muted hover:text-ink'}`
      }
    >
      {children}
    </NavLink>
  );
}

/**
 * Switches league while keeping the current section (e.g. /wnba/stats → /other/stats). Only
 * shown when there is more than one league, so a single-league site has no dead control.
 */
function LeagueSwitcher({ leagues, active }: { leagues: League[]; active: string }) {
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const { league: inRoute } = useParams();

  const onChange = (code: string) => {
    const section = inRoute ? pathname.split('/').slice(2).join('/') : '';
    void navigate(`/${code}${section ? `/${section}` : ''}`);
  };

  return (
    <label className="flex items-center gap-2 text-sm">
      <span className="text-muted">League</span>
      <select
        value={active}
        onChange={(event) => onChange(event.target.value)}
        className="rounded-md border border-line bg-card px-2 py-1"
      >
        {leagues.map((league) => (
          <option key={league.code} value={league.code}>
            {league.name}
          </option>
        ))}
      </select>
    </label>
  );
}
