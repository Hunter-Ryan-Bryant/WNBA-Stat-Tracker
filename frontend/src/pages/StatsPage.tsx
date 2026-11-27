import { useQuery } from '@tanstack/react-query';
import { useMemo } from 'react';
import { Link } from 'react-router';
import { queries } from '../api/queries';
import type { RankedStatLine, StatsQuery } from '../api/types';
import { Segmented, SelectField } from '../components/controls';
import { Pagination } from '../components/Pagination';
import { EmptyState, ErrorMessage, TableSkeleton } from '../components/states';
import { StatTable, type LeadingColumn } from '../components/StatTable';
import { useLeague } from '../league/LeagueContext';
import { formatTeams } from '../lib/format';
import { intParam, useSearchParamsState } from '../lib/useSearchParamsState';
import { useDocumentTitle } from '../lib/useDocumentTitle';
import { statViewsFor } from '../sports';

const PAGE_SIZE = 25;
const ALL = '';

const rankColumn: LeadingColumn<RankedStatLine> = {
  id: 'rank',
  header: '#',
  cell: (line) => line.rank,
  align: 'right',
};
const playerColumn: LeadingColumn<RankedStatLine> = {
  id: 'player',
  header: 'Player',
  sticky: true,
  cell: (line) => (
    <Link to={`/players/${line.player.slug}`} className="font-medium hover:text-accent hover:underline">
      {line.player.name}
    </Link>
  ),
};
const teamColumn: LeadingColumn<RankedStatLine> = {
  id: 'team',
  header: 'Team',
  cell: (line) => formatTeams(line.teams),
  hideOnMobile: true,
};
const seasonsColumn: LeadingColumn<RankedStatLine> = {
  id: 'seasons',
  header: 'Seasons',
  cell: (line) => line.seasonsPlayed,
  align: 'right',
  hideOnMobile: true,
};
const positionColumn: LeadingColumn<RankedStatLine> = {
  id: 'position',
  header: 'Pos',
  cell: (line) => line.position ?? '—',
  hideOnMobile: true,
};

/**
 * The full player stats table: one season or careers, filtered by team and position, sorted and
 * paginated by the API. Every control is a URL parameter, so any view can be shared.
 */
export function StatsPage() {
  const { league, fields } = useLeague();
  const [params, update] = useSearchParamsState();
  useDocumentTitle(`${league.name} player stats`);

  const career = params.get('scope') === 'career';
  const season = params.get('season') ?? undefined;
  const team = career ? undefined : (params.get('team') ?? undefined);
  const position = params.get('position') ?? undefined;
  const qualified = params.get('qualified') !== 'false';
  const sort = params.get('sort') ?? fields.defaultSort;
  const ascending = params.get('dir') === 'asc';
  const page = intParam(params, 'page', 0);

  const views = useMemo(() => statViewsFor(fields.sport, fields.fields), [fields]);
  const view = views.find((candidate) => candidate.id === params.get('view')) ?? views[0];
  // Always show the sorted stat, even if the chosen view doesn't include it.
  const columns = useMemo(() => {
    const sortField = fields.fields.find((field) => field.key === sort);
    return sortField && !view.fields.includes(sortField) ? [...view.fields, sortField] : view.fields;
  }, [fields, view, sort]);

  const query: StatsQuery = {
    season: career ? undefined : season,
    scope: career ? 'CAREER' : undefined,
    team,
    position,
    qualified,
    sort,
    dir: ascending ? 'asc' : 'desc',
    page,
    size: PAGE_SIZE,
  };
  const stats = useQuery(queries.stats(league.code, query));
  const seasons = useQuery(queries.seasons(league.code));
  const teams = useQuery({ ...queries.teams(league.code, season), enabled: !career });

  const leading = useMemo(
    () => [rankColumn, playerColumn, career ? seasonsColumn : teamColumn, positionColumn],
    [career],
  );
  const sortControl = useMemo(
    () => ({
      key: sort,
      desc: !ascending,
      onChange: (key: string, desc: boolean) => update({ sort: key, dir: desc ? null : 'asc' }),
    }),
    [sort, ascending, update],
  );

  return (
    <div className="space-y-4">
      <header>
        <h1 className="text-2xl font-bold tracking-tight">Player stats</h1>
        <p className="mt-1 text-sm text-muted">
          {career
            ? `Career totals and averages across the seasons in this dataset.`
            : `${stats.data?.season ?? season ?? league.latestSeason ?? ''} regular season.`}{' '}
          Click a column to sort.
        </p>
      </header>

      <div className="flex flex-wrap items-end gap-3">
        <Segmented
          label="Scope"
          value={career ? 'career' : 'season'}
          options={[
            { value: 'season', label: 'Season' },
            { value: 'career', label: 'Career' },
          ]}
          onChange={(value) => update({ scope: value === 'career' ? 'career' : null })}
        />
        <SelectField
          label="Season"
          value={season ?? ALL}
          disabled={career}
          options={[
            { value: ALL, label: 'Latest' },
            ...(seasons.data ?? []).map((s) => ({ value: s.label, label: s.label })),
          ]}
          onChange={(value) => update({ season: value, team: null })}
        />
        {!career && (
          <SelectField
            label="Team"
            value={team ?? ALL}
            options={[
              { value: ALL, label: 'All teams' },
              ...(teams.data ?? []).map((t) => ({ value: t.abbreviation, label: t.fullName })),
            ]}
            onChange={(value) => update({ team: value })}
          />
        )}
        <SelectField
          label="Position"
          value={position ?? ALL}
          options={[
            { value: ALL, label: 'All positions' },
            ...fields.positions.map((p) => ({ value: p, label: p })),
          ]}
          onChange={(value) => update({ position: value })}
        />
        <label className="flex items-center gap-2 pb-1.5 text-sm">
          <input
            type="checkbox"
            checked={qualified}
            onChange={(event) => update({ qualified: event.target.checked ? null : 'false' })}
            className="size-4 accent-[var(--accent)]"
          />
          Qualified players only
        </label>
      </div>

      {views.length > 1 && (
        <Segmented
          label="Columns"
          value={view.id}
          options={views.map((v) => ({ value: v.id, label: v.label }))}
          onChange={(value) => update({ view: value === views[0].id ? null : value }, { replace: true })}
        />
      )}

      {stats.isPending ? (
        <TableSkeleton />
      ) : stats.isError ? (
        <ErrorMessage error={stats.error} onRetry={() => void stats.refetch()} />
      ) : stats.data.content.length === 0 ? (
        <EmptyState title="No players match these filters">
          {qualified
            ? 'Try including players who don’t meet the qualifying minimums.'
            : 'Try widening the filters.'}
        </EmptyState>
      ) : (
        <div className={`space-y-3 ${stats.isPlaceholderData ? 'opacity-60 transition-opacity' : ''}`}>
          <StatTable
            caption={`${league.name} player stats, sorted by ${sort}`}
            rows={stats.data.content}
            getRowId={(line) => `${line.player.slug}-${line.season ?? 'career'}`}
            leading={leading}
            fields={columns}
            sort={sortControl}
          />
          <Pagination
            page={stats.data.page}
            totalPages={stats.data.totalPages}
            totalElements={stats.data.totalElements}
            noun="player"
            onChange={(next) => update({ page: next || null })}
          />
          {stats.data.qualifier && (
            <p className="text-xs text-muted">Qualifying minimum for this stat: {stats.data.qualifier}.</p>
          )}
        </div>
      )}
    </div>
  );
}
