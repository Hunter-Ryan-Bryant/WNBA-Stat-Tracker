import { Link } from 'react-router';
import type { LeaderBoard } from '../api/types';
import { formatStat, formatTeams } from '../lib/format';

/** Top players for one stat. The stat's label and format come from its field metadata. */
export function LeaderCard({ board, league }: { board: LeaderBoard; league: string }) {
  const { field, leaders, qualifier } = board;
  return (
    <section className="flex flex-col rounded-lg border border-line bg-card">
      <header className="flex items-baseline justify-between gap-2 px-4 pt-3">
        <h3 className="font-semibold">{field.label}</h3>
        <Link
          to={`/${league}/stats?sort=${encodeURIComponent(field.key)}`}
          className="text-xs text-accent hover:underline"
          aria-label={`Full ${field.label} leaderboard`}
        >
          All
        </Link>
      </header>
      {leaders.length === 0 ? (
        <p className="px-4 py-3 text-sm text-muted">No qualified players yet.</p>
      ) : (
        <ol className="flex-1 px-4 py-2">
          {leaders.map((line) => (
            <li key={line.player.slug} className="flex items-baseline gap-3 py-1 text-sm">
              <span className="w-4 text-right text-muted tabular-nums">{line.rank}</span>
              <span className="min-w-0 flex-1 truncate">
                <Link to={`/players/${line.player.slug}`} className="hover:text-accent hover:underline">
                  {line.player.name}
                </Link>
                <span className="ml-2 text-xs text-muted">{formatTeams(line.teams)}</span>
              </span>
              <span className="font-semibold tabular-nums">
                {formatStat(line.stats[field.key], field.kind, { unit: true })}
              </span>
            </li>
          ))}
        </ol>
      )}
      {qualifier && <p className="border-t border-line px-4 py-2 text-xs text-muted">Min: {qualifier}</p>}
    </section>
  );
}
