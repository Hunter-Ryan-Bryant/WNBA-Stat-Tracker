import { Link } from 'react-router';
import type { Standings } from '../api/types';
import { formatStat } from '../lib/format';
import { Card } from './controls';

/**
 * Standings by group (conference, or the whole league), with whatever columns the sport defines:
 * W, L, PCT, GB for basketball. Team names link to the team's page for the same season.
 */
export function StandingsTable({
  standings,
  league,
  season,
  highlight,
}: {
  standings: Standings;
  league: string;
  /** The season chosen in the URL, carried into team links; omit for the latest season. */
  season?: string;
  /** A team abbreviation to emphasise. */
  highlight?: string;
}) {
  const query = season ? `?season=${encodeURIComponent(season)}` : '';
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
                  <th key={column.key} scope="col" className="pb-2 pl-3 text-right font-medium">
                    <abbr title={column.label} className="no-underline">
                      {column.abbreviation}
                    </abbr>
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {group.rows.map((row) => {
                const current = row.team.abbreviation === highlight;
                return (
                  <tr
                    key={row.team.abbreviation}
                    aria-current={current ? 'true' : undefined}
                    className={`border-t border-line ${current ? 'bg-accent-soft font-semibold' : ''}`}
                  >
                    <td className="py-1.5 text-muted tabular-nums">{row.rank}</td>
                    <td className="py-1.5">
                      <Link
                        to={`/${league}/teams/${row.team.abbreviation}${query}`}
                        className="hover:text-accent hover:underline"
                      >
                        {row.team.city} {row.team.name}
                      </Link>
                    </td>
                    {standings.columns.map((column) => (
                      <td key={column.key} className="py-1.5 pl-3 text-right tabular-nums">
                        {formatStat(row.values[column.key], column.kind)}
                      </td>
                    ))}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </Card>
      ))}
    </div>
  );
}
