import { useQuery } from '@tanstack/react-query';
import { useId } from 'react';
import { Link } from 'react-router';
import { queries } from '../api/queries';
import type { TeamSummary } from '../api/types';
import { SeasonSelect } from '../components/SeasonSelect';
import { EmptyState, ErrorMessage, TableSkeleton } from '../components/states';
import { useLeague } from '../league/LeagueContext';
import { formatRecord } from '../lib/format';
import { useSearchParamsState } from '../lib/useSearchParamsState';
import { useDocumentTitle } from '../lib/useDocumentTitle';

/** Teams grouped by conference; leagues without conferences get one group. */
function groupByConference(teams: TeamSummary[]): { name: string; teams: TeamSummary[] }[] {
  const groups = new Map<string, TeamSummary[]>();
  for (const team of teams) {
    const name = team.conferenceName ?? 'League';
    groups.set(name, [...(groups.get(name) ?? []), team]);
  }
  return [...groups].map(([name, members]) => ({ name, teams: members }));
}

export function TeamsPage() {
  const { league } = useLeague();
  const [params, update] = useSearchParamsState();
  const season = params.get('season') ?? undefined;
  const teams = useQuery(queries.teams(league.code, season));
  const headingId = useId();
  useDocumentTitle(`${league.name} teams`);
  const query = season ? `?season=${encodeURIComponent(season)}` : '';

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <h1 className="text-2xl font-bold tracking-tight">Teams</h1>
        <SeasonSelect league={league.code} value={season} onChange={(value) => update({ season: value })} />
      </div>

      {teams.isPending ? (
        <TableSkeleton rows={6} />
      ) : teams.isError ? (
        <ErrorMessage error={teams.error} onRetry={() => void teams.refetch()} />
      ) : teams.data.length === 0 ? (
        <EmptyState title="No teams played this season" />
      ) : (
        groupByConference(teams.data).map((group, index) => (
          <section key={group.name} aria-labelledby={`${headingId}-${index}`} className="space-y-2">
            <h2 id={`${headingId}-${index}`} className="text-lg font-semibold">
              {group.name}
            </h2>
            <ul className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
              {group.teams.map((team) => (
                <li key={team.abbreviation}>
                  <Link
                    to={`/${league.code}/teams/${team.abbreviation}${query}`}
                    className="flex items-center justify-between gap-3 rounded-lg border border-line bg-card px-4 py-3 hover:border-accent"
                  >
                    <span>
                      <span className="block font-medium">{team.fullName}</span>
                      <span className="text-xs text-muted">{team.abbreviation}</span>
                    </span>
                    <span className="text-sm tabular-nums" aria-label={`Record ${formatRecord(team)}`}>
                      {formatRecord(team)}
                    </span>
                  </Link>
                </li>
              ))}
            </ul>
          </section>
        ))
      )}
    </div>
  );
}
