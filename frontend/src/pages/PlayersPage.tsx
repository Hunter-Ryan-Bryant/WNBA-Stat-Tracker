import { useQuery } from '@tanstack/react-query';
import { useEffect, useId, useRef, useState } from 'react';
import { Link } from 'react-router';
import { queries } from '../api/queries';
import { SelectField } from '../components/controls';
import { Pagination } from '../components/Pagination';
import { EmptyState, ErrorMessage, TableSkeleton } from '../components/states';
import { intParam, useSearchParamsState } from '../lib/useSearchParamsState';
import { useDocumentTitle } from '../lib/useDocumentTitle';

export const SEARCH_DEBOUNCE_MS = 250;
const PAGE_SIZE = 30;

/** Player directory and search. Players are global, so this spans every league. */
export function PlayersPage() {
  const [params, update] = useSearchParamsState();
  const q = params.get('q') ?? '';
  const league = params.get('league') ?? '';
  const page = intParam(params, 'page', 0);
  useDocumentTitle('Players');

  const leagues = useQuery(queries.leagues());
  const players = useQuery(
    queries.playerSearch({ q: q || undefined, league: league || undefined, page, size: PAGE_SIZE }),
  );
  const leagueNames = new Map((leagues.data ?? []).map((l) => [l.code, l.name]));

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold tracking-tight">Players</h1>

      <div className="flex flex-wrap items-end gap-3">
        <SearchBox initial={q} onSearch={(value) => update({ q: value }, { replace: true })} />
        {leagues.data && leagues.data.length > 1 && (
          <SelectField
            label="League"
            width="w-56"
            value={league}
            options={[
              { value: '', label: 'All leagues' },
              ...leagues.data.map((l) => ({ value: l.code, label: l.name })),
            ]}
            onChange={(value) => update({ league: value })}
          />
        )}
      </div>

      {players.isPending ? (
        <TableSkeleton rows={6} />
      ) : players.isError ? (
        <ErrorMessage error={players.error} onRetry={() => void players.refetch()} />
      ) : players.data.content.length === 0 ? (
        <EmptyState title={q ? `No players match “${q}”` : 'No players yet'} />
      ) : (
        <div className={`space-y-3 ${players.isPlaceholderData ? 'opacity-60' : ''}`}>
          <ul className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
            {players.data.content.map((player) => (
              <li key={player.slug}>
                <Link
                  to={`/players/${player.slug}`}
                  className="flex items-center justify-between gap-2 rounded-lg border border-line bg-card px-4 py-3 hover:border-accent"
                >
                  <span className="font-medium">{player.displayName}</span>
                  <span className="flex gap-1">
                    {player.leagues.map((code) => (
                      <span
                        key={code}
                        title={leagueNames.get(code)}
                        className="rounded bg-row-alt px-1.5 py-0.5 text-xs text-muted uppercase"
                      >
                        {code}
                      </span>
                    ))}
                  </span>
                </Link>
              </li>
            ))}
          </ul>
          <Pagination
            page={players.data.page}
            totalPages={players.data.totalPages}
            totalElements={players.data.totalElements}
            noun="player"
            onChange={(next) => update({ page: next || null })}
          />
        </div>
      )}
    </div>
  );
}

/** Type-ahead search: updates the URL (and so the query) once typing pauses. */
function SearchBox({ initial, onSearch }: { initial: string; onSearch: (value: string) => void }) {
  const id = useId();
  const [text, setText] = useState(initial);
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined);
  useEffect(() => () => clearTimeout(timer.current), []);

  const onChange = (value: string) => {
    setText(value);
    clearTimeout(timer.current);
    timer.current = setTimeout(() => onSearch(value.trim()), SEARCH_DEBOUNCE_MS);
  };

  return (
    <div className="flex min-w-64 flex-1 flex-col gap-1 sm:max-w-sm">
      <label htmlFor={id} className="text-xs font-medium text-muted">
        Search by name
      </label>
      <input
        id={id}
        type="search"
        value={text}
        placeholder="e.g. Jordan"
        autoComplete="off"
        onChange={(event) => onChange(event.target.value)}
        className="rounded-md border border-line bg-card px-3 py-1.5 text-sm"
      />
    </div>
  );
}
