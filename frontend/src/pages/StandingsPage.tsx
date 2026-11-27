import { useQuery } from '@tanstack/react-query';
import { queries } from '../api/queries';
import { SeasonSelect } from '../components/SeasonSelect';
import { StandingsTable } from '../components/StandingsTable';
import { ErrorMessage, TableSkeleton } from '../components/states';
import { useLeague } from '../league/LeagueContext';
import { useSearchParamsState } from '../lib/useSearchParamsState';
import { useDocumentTitle } from '../lib/useDocumentTitle';

/** Standings for any season. Columns and ordering rules come from the league's sport. */
export function StandingsPage() {
  const { league } = useLeague();
  const [params, update] = useSearchParamsState();
  const season = params.get('season') ?? undefined;
  const standings = useQuery(queries.standings(league.code, season));
  useDocumentTitle(`${league.name} standings`);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Standings</h1>
          {standings.data && (
            <p className="mt-1 text-sm text-muted">{standings.data.season} regular season</p>
          )}
        </div>
        <SeasonSelect league={league.code} value={season} onChange={(value) => update({ season: value })} />
      </div>
      {standings.isPending ? (
        <TableSkeleton rows={8} />
      ) : standings.isError ? (
        <ErrorMessage error={standings.error} onRetry={() => void standings.refetch()} />
      ) : (
        <StandingsTable standings={standings.data} league={league.code} season={season} />
      )}
    </div>
  );
}
