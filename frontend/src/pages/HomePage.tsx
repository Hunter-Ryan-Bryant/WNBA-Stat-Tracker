import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router';
import { queries } from '../api/queries';
import type { Standings } from '../api/types';
import { Card } from '../components/controls';
import { LeaderCard } from '../components/LeaderCard';
import { ErrorMessage, Loading } from '../components/states';
import { useLeague } from '../league/LeagueContext';
import { formatCoverage, formatStat } from '../lib/format';
import { useDocumentTitle } from '../lib/useDocumentTitle';

export function HomePage() {
  const { league } = useLeague();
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
          <Loading label="Loading leaders…" />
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
        <h2 id="standings-heading" className="mb-3 text-xl font-semibold">
          Standings
        </h2>
        {standings.isPending ? (
          <Loading label="Loading standings…" />
        ) : standings.isError ? (
          <ErrorMessage error={standings.error} onRetry={() => void standings.refetch()} />
        ) : (
          <StandingsSnapshot standings={standings.data} />
        )}
      </section>
    </div>
  );
}

/** Each conference's table, with whatever columns the sport defines (W, L, PCT, GB for basketball). */
function StandingsSnapshot({ standings }: { standings: Standings }) {
  return (
    <div className="grid gap-4 md:grid-cols-2">
      {standings.groups.map((group) => (
        <Card key={group.code ?? 'league'} title={group.name}>
          <table className="w-full text-sm">
            <caption className="sr-only">
              {group.name} standings, {standings.season}
            </caption>
            <thead className="text-xs text-muted uppercase">
              <tr>
                <th scope="col" className="w-6 pb-2 text-left font-medium">
                  #
                </th>
                <th scope="col" className="pb-2 text-left font-medium">
                  Team
                </th>
                {standings.columns.map((column) => (
                  <th key={column.key} scope="col" className="pb-2 text-right font-medium">
                    <abbr title={column.label} className="no-underline">
                      {column.abbreviation}
                    </abbr>
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {group.rows.map((row) => (
                <tr key={row.team.abbreviation} className="border-t border-line">
                  <td className="py-1.5 text-muted tabular-nums">{row.rank}</td>
                  <td className="py-1.5">
                    {row.team.city} {row.team.name}
                  </td>
                  {standings.columns.map((column) => (
                    <td key={column.key} className="py-1.5 text-right tabular-nums">
                      {formatStat(row.values[column.key], column.kind)}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      ))}
    </div>
  );
}
