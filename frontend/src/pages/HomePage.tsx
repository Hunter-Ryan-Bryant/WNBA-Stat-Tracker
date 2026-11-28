import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router';
import { queries } from '../api/queries';
import { LeaderCard } from '../components/LeaderCard';
import { StandingsTable } from '../components/StandingsTable';
import { ErrorMessage } from '../components/states';
import { useLeague } from '../league/LeagueContext';
import { formatCoverage } from '../lib/format';
import { useDocumentTitle } from '../lib/useDocumentTitle';

export function HomePage() {
  const { league, fields } = useLeague();
  const leaders = useQuery(queries.leaders(league.code));
  const standings = useQuery(queries.standings(league.code));
  const coverage = formatCoverage(league.coverage);
  useDocumentTitle(league.name);

  return (
    <div className="space-y-8">
      <section>
        <p className="text-sm font-medium text-accent">{league.sportName}</p>
        <h1 className="mt-1 text-3xl font-bold tracking-tight">{league.name}</h1>
        <p className="mt-2 text-muted">
          {league.latestSeason
            ? `${league.latestSeason} season leaders and standings`
            : 'No seasons loaded yet'}
          {coverage && ` · Data covers ${coverage}`}
        </p>
        <Link
          to={`/${league.code}/stats`}
          className="mt-4 inline-block rounded-md bg-accent px-4 py-2 text-sm font-medium text-surface hover:opacity-90"
        >
          Explore all player stats
        </Link>
      </section>

      <section aria-labelledby="leaders-heading">
        <h2 id="leaders-heading" className="mb-3 text-xl font-semibold">
          League leaders
        </h2>
        {leaders.isPending ? (
          <CardSkeletons
            count={fields.leaderStats.length}
            label="Loading leaders"
            height="h-64"
            columns="sm:grid-cols-2 lg:grid-cols-4"
          />
        ) : leaders.isError ? (
          <ErrorMessage error={leaders.error} onRetry={() => void leaders.refetch()} />
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {leaders.data.boards.map((board) => (
              <LeaderCard key={board.field.key} board={board} league={league.code} />
            ))}
          </div>
        )}
      </section>

      <section aria-labelledby="standings-heading">
        <div className="mb-3 flex items-baseline justify-between gap-2">
          <h2 id="standings-heading" className="text-xl font-semibold">
            Standings
          </h2>
          <Link to={`/${league.code}/standings`} className="text-sm text-accent hover:underline">
            Full standings →
          </Link>
        </div>
        {standings.isPending ? (
          <CardSkeletons count={2} label="Loading standings" height="h-72" columns="md:grid-cols-2" />
        ) : standings.isError ? (
          <ErrorMessage error={standings.error} onRetry={() => void standings.refetch()} />
        ) : (
          <StandingsTable standings={standings.data} league={league.code} />
        )}
      </section>
    </div>
  );
}

/** Placeholders the size of the cards they stand in for, so nothing jumps when data arrives. */
function CardSkeletons({
  count,
  label,
  height,
  columns,
}: {
  count: number;
  label: string;
  height: string;
  columns: string;
}) {
  return (
    <div role="status" aria-label={label} className={`grid gap-4 ${columns}`}>
      {Array.from({ length: count }, (_, i) => (
        <div key={i} className={`${height} animate-pulse rounded-lg border border-line bg-card`} />
      ))}
    </div>
  );
}
