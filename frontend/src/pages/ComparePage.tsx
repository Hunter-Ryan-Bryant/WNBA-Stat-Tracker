import { useQuery } from '@tanstack/react-query';
import { useMemo } from 'react';
import { Link } from 'react-router';
import { ApiError } from '../api/client';
import { queries } from '../api/queries';
import type { Comparison, StatField } from '../api/types';
import { Card, Segmented, SelectField } from '../components/controls';
import { PlayerPicker } from '../components/PlayerPicker';
import { CAREER, SeasonSelect } from '../components/SeasonSelect';
import { EmptyState, ErrorMessage, TableSkeleton } from '../components/states';
import { TrendChart } from '../components/TrendChart';
import { useLeague } from '../league/LeagueContext';
import { bestPlayers } from '../lib/compare';
import { formatStat, formatTeams } from '../lib/format';
import { useSearchParamsState } from '../lib/useSearchParamsState';
import { useDocumentTitle } from '../lib/useDocumentTitle';
import { chartableFields, statViewsFor } from '../sports';

const MAX_COMPARED = 4;

/** Slugs from `?players=a,b`: trimmed, de-duplicated, at most four. */
function parsePlayers(param: string | null): string[] {
  const slugs = (param ?? '')
    .split(',')
    .map((slug) => slug.trim())
    .filter(Boolean);
  return [...new Set(slugs)].slice(0, MAX_COMPARED);
}

/** "jordan-abernathy" → "Jordan Abernathy", until the API supplies the real name. */
function nameFromSlug(slug: string): string {
  return slug
    .split('-')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');
}

/** Two to four players side by side, for one season or their careers in this league. */
export function ComparePage() {
  const { league, fields } = useLeague();
  const [params, update] = useSearchParamsState();
  const players = parsePlayers(params.get('players'));
  const season = params.get('season') ?? undefined;
  const comparison = useQuery({
    ...queries.compare(league.code, players, season),
    enabled: players.length >= 2,
  });
  useDocumentTitle('Compare players');

  const names = new Map(comparison.data?.players.map((p) => [p.player.slug, p.player.name]));
  const setPlayers = (slugs: string[]) => update({ players: slugs.join(',') || null });

  const views = useMemo(() => statViewsFor(fields.sport, fields.fields), [fields]);
  const view = views.find((candidate) => candidate.id === params.get('view')) ?? views[0];

  return (
    <div className="space-y-6">
      <header>
        <h1 className="text-2xl font-bold tracking-tight">Compare players</h1>
        <p className="mt-1 text-sm text-muted">
          Up to {MAX_COMPARED} players from {league.name}, for one season or their careers. The best value in
          each row is highlighted.
        </p>
      </header>

      <div className="space-y-3">
        <div className="flex flex-wrap items-end gap-3">
          <PlayerPicker
            league={league.code}
            exclude={players}
            disabled={players.length >= MAX_COMPARED}
            onPick={(slug) => setPlayers([...players, slug])}
          />
          <SeasonSelect
            league={league.code}
            value={season}
            includeCareer
            onChange={(value) => update({ season: value })}
          />
        </div>
        {players.length > 0 && (
          <ul className="flex flex-wrap gap-2" aria-label="Selected players">
            {players.map((slug) => {
              const name = names.get(slug) ?? nameFromSlug(slug);
              return (
                <li
                  key={slug}
                  className="flex items-center gap-1 rounded-full border border-line bg-card py-1 pr-1 pl-3 text-sm"
                >
                  {name}
                  <button
                    type="button"
                    aria-label={`Remove ${name}`}
                    onClick={() => setPlayers(players.filter((s) => s !== slug))}
                    className="grid size-6 place-items-center rounded-full text-muted hover:bg-row-alt hover:text-ink"
                  >
                    <span aria-hidden="true">×</span>
                  </button>
                </li>
              );
            })}
          </ul>
        )}
      </div>

      {players.length < 2 ? (
        <EmptyState title="Pick at least two players">
          Search above to add players, or start from a player’s page.
        </EmptyState>
      ) : comparison.isPending ? (
        <TableSkeleton rows={10} />
      ) : comparison.isError ? (
        <CompareError
          error={comparison.error}
          onRemove={(missing) => setPlayers(players.filter((s) => !missing.includes(s)))}
          onRetry={() => void comparison.refetch()}
        />
      ) : (
        <div className={`space-y-6 ${comparison.isPlaceholderData ? 'opacity-60' : ''}`}>
          {views.length > 1 && (
            <Segmented
              label="Columns"
              value={view.id}
              options={views.map((v) => ({ value: v.id, label: v.label }))}
              onChange={(value) => update({ view: value === views[0].id ? null : value }, { replace: true })}
            />
          )}
          <CompareTable comparison={comparison.data} fields={view.fields} />
          <CompareTrend
            comparison={comparison.data}
            statKey={params.get('stat') ?? fields.defaultSort}
            onStat={(stat) => update({ stat }, { replace: true })}
          />
        </div>
      )}
    </div>
  );
}

/** A 404 names the unknown players; offer to drop them instead of a dead end. */
function CompareError({
  error,
  onRemove,
  onRetry,
}: {
  error: unknown;
  onRemove: (missing: string[]) => void;
  onRetry: () => void;
}) {
  if (error instanceof ApiError && error.status === 404 && error.problem?.key) {
    const missing = error.problem.key.split(',').map((slug) => slug.trim());
    return (
      <div role="alert" className="rounded-lg border border-line bg-card p-4">
        <p className="font-medium">{error.problem.detail ?? 'Some players were not found'}</p>
        <button
          type="button"
          onClick={() => onRemove(missing)}
          className="mt-3 rounded-md border border-line px-3 py-1.5 text-sm hover:bg-row-alt"
        >
          Remove {missing.length === 1 ? 'that player' : 'those players'}
        </button>
      </div>
    );
  }
  return <ErrorMessage error={error} onRetry={onRetry} />;
}

/** Stats down the side, players across: the layout that makes a head-to-head easy to read. */
function CompareTable({ comparison, fields }: { comparison: Comparison; fields: StatField[] }) {
  const career = comparison.season === CAREER;
  const subtitle = (line: Comparison['players'][number]['line']) => {
    if (!line) {
      return career ? 'No stats in this league' : `No ${comparison.season} stats`;
    }
    return career
      ? `${line.seasonsPlayed ?? 0} seasons`
      : `${formatTeams(line.teams)} · ${line.position ?? '—'}`;
  };

  return (
    <div className="overflow-x-auto rounded-lg border border-line bg-card">
      <table className="w-full border-collapse text-sm">
        <caption className="sr-only">
          {career ? 'Career' : comparison.season} comparison of{' '}
          {comparison.players.map((p) => p.player.name).join(', ')}
        </caption>
        <thead className="border-b border-line">
          <tr>
            <th
              scope="col"
              className="sticky left-0 bg-card px-3 py-3 text-left text-xs font-medium text-muted uppercase"
            >
              {career ? 'Career' : comparison.season}
            </th>
            {comparison.players.map(({ player, line }) => (
              <th key={player.slug} scope="col" className="px-3 py-3 text-right align-bottom">
                <Link
                  to={`/players/${player.slug}`}
                  className="font-semibold hover:text-accent hover:underline"
                >
                  {player.name}
                </Link>
                <span className={`block text-xs font-normal ${line ? 'text-muted' : 'text-accent'}`}>
                  {subtitle(line)}
                </span>
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {fields.map((field) => {
            const values = comparison.players.map((p) => p.line?.stats[field.key] ?? null);
            const best = bestPlayers(values, field.higherIsBetter);
            return (
              <tr key={field.key} className="border-b border-line last:border-0">
                <th
                  scope="row"
                  className="sticky left-0 bg-card px-3 py-2 text-left font-normal whitespace-nowrap"
                >
                  <abbr title={field.label} className="font-medium no-underline">
                    {field.abbreviation}
                  </abbr>
                  <span className="ml-2 hidden text-xs text-muted sm:inline">{field.label}</span>
                </th>
                {values.map((value, index) => (
                  <td
                    key={comparison.players[index]?.player.slug ?? index}
                    className={`px-3 py-2 text-right tabular-nums ${best.has(index) ? 'bg-accent-soft font-semibold text-accent' : ''}`}
                  >
                    {formatStat(value, field.kind)}
                    {best.has(index) && <span className="sr-only"> (best)</span>}
                  </td>
                ))}
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

/** Every compared player's season-by-season line for one stat. */
function CompareTrend({
  comparison,
  statKey,
  onStat,
}: {
  comparison: Comparison;
  statKey: string;
  onStat: (key: string) => void;
}) {
  const chartable = chartableFields(comparison.fields);
  const field = chartable.find((f) => f.key === statKey) ?? chartable[0];
  const series = comparison.players
    .filter((p) => p.trend.length > 0)
    .map((p) => ({
      id: p.player.slug,
      label: p.player.name,
      points: p.trend.map((point) => ({ season: point.season, stats: point.values })),
    }));
  if (!field || series.length === 0) {
    return null;
  }
  return (
    <Card
      title={`${field.label} by season`}
      action={
        <SelectField
          label="Stat"
          width="w-56"
          value={field.key}
          options={chartable.map((f) => ({ value: f.key, label: f.label }))}
          onChange={onStat}
        />
      }
    >
      <TrendChart field={field} series={series} />
    </Card>
  );
}
