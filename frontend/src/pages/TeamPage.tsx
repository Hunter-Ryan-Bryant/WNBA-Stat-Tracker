import { useQuery } from '@tanstack/react-query';
import { useMemo } from 'react';
import { Link, useParams } from 'react-router';
import { isNotFound } from '../api/client';
import { queries } from '../api/queries';
import type { StatField, StatLine, TeamDetail } from '../api/types';
import { NotFound } from '../app/NotFound';
import { Card, Segmented } from '../components/controls';
import { SeasonSelect } from '../components/SeasonSelect';
import { EmptyState, ErrorMessage, Loading, TableSkeleton } from '../components/states';
import { StatTable, type LeadingColumn } from '../components/StatTable';
import { TrendChart } from '../components/TrendChart';
import { useLeague } from '../league/LeagueContext';
import { formatRecord, formatStat, ordinal, winShare } from '../lib/format';
import { sortRows } from '../lib/sort';
import { useSearchParamsState } from '../lib/useSearchParamsState';
import { useDocumentTitle } from '../lib/useDocumentTitle';
import { statViewsFor } from '../sports';

/** Every sport records wins and losses, so win share works for any league. */
const winShareField: StatField = {
  key: 'win_share',
  label: 'Win percentage',
  abbreviation: 'PCT',
  kind: 'PERCENTAGE',
  group: 'record',
  sortable: false,
  higherIsBetter: true,
};

const rosterColumns: LeadingColumn<StatLine>[] = [
  {
    id: 'player',
    header: 'Player',
    sticky: true,
    cell: (line) => (
      <Link to={`/players/${line.player.slug}`} className="font-medium hover:text-accent hover:underline">
        {line.player.name}
      </Link>
    ),
  },
  { id: 'position', header: 'Pos', cell: (line) => line.position ?? '—', hideOnMobile: true },
];

/** One team's season: record and standing, the roster's stats, and its record across seasons. */
export function TeamPage() {
  const { league } = useLeague();
  const { team: abbreviation = '' } = useParams();
  const [params, update] = useSearchParamsState();
  const season = params.get('season') ?? undefined;
  const team = useQuery(queries.team(league.code, abbreviation, season));
  useDocumentTitle(team.data ? `${team.data.fullName} ${team.data.season}` : undefined);

  if (team.isPending) {
    return <Loading label="Loading team…" />;
  }
  if (team.isError) {
    return isNotFound(team.error) ? (
      <NotFound what="team" />
    ) : (
      <ErrorMessage error={team.error} onRetry={() => void team.refetch()} />
    );
  }

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <TeamHeader team={team.data} />
        <SeasonSelect league={league.code} value={season} onChange={(value) => update({ season: value })} />
      </div>
      <Roster abbreviation={abbreviation} season={season} label={team.data.season} />
      <History abbreviation={abbreviation} current={team.data.season} />
    </div>
  );
}

function TeamHeader({ team }: { team: TeamDetail }) {
  const { fields } = useLeague();
  const { standing } = team;
  return (
    <header>
      <p className="text-sm font-medium text-accent">
        {team.season}
        {team.conferenceName && ` · ${team.conferenceName}`}
      </p>
      <h1 className="mt-1 text-3xl font-bold tracking-tight">{team.fullName}</h1>
      <p className="mt-2 text-lg">
        <span className="font-semibold tabular-nums">{formatRecord(team)}</span>
        {standing && (
          <span className="text-muted">
            {' '}
            · {ordinal(standing.rank)} in {standing.groupCode ? standing.groupName : 'the league'}
          </span>
        )}
      </p>
      {standing && (
        <dl className="mt-3 flex flex-wrap gap-x-6 gap-y-2 text-sm">
          {fields.standingsColumns.map((column) => (
            <div key={column.key}>
              <dt className="text-xs text-muted">
                <abbr title={column.label} className="no-underline">
                  {column.abbreviation}
                </abbr>
              </dt>
              <dd className="font-medium tabular-nums">
                {formatStat(standing.values[column.key], column.kind)}
              </dd>
            </div>
          ))}
        </dl>
      )}
    </header>
  );
}

/** Each player's stats for this team only (a traded player shows just their stint here). */
function Roster({ abbreviation, season, label }: { abbreviation: string; season?: string; label: string }) {
  const { league, fields } = useLeague();
  const [params, update] = useSearchParamsState();
  const roster = useQuery(queries.roster(league.code, abbreviation, season));

  const views = useMemo(() => statViewsFor(fields.sport, fields.fields), [fields]);
  const view = views.find((candidate) => candidate.id === params.get('view')) ?? views[0];
  const sort = params.get('sort') ?? fields.defaultSort;
  const desc = params.get('dir') !== 'asc';
  const columns = useMemo(() => {
    const sortField = fields.fields.find((field) => field.key === sort);
    return sortField && !view.fields.includes(sortField) ? [...view.fields, sortField] : view.fields;
  }, [fields, view, sort]);
  const rows = useMemo(() => sortRows(roster.data ?? [], sort, desc), [roster.data, sort, desc]);
  const sortControl = useMemo(
    () => ({
      key: sort,
      desc,
      onChange: (key: string, nextDesc: boolean) =>
        update({ sort: key, dir: nextDesc ? null : 'asc' }, { replace: true }),
    }),
    [sort, desc, update],
  );

  return (
    <section aria-labelledby="roster-heading" className="space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 id="roster-heading" className="text-xl font-semibold">
          {label} roster
        </h2>
        {views.length > 1 && (
          <Segmented
            label="Columns"
            value={view.id}
            options={views.map((v) => ({ value: v.id, label: v.label }))}
            onChange={(value) => update({ view: value === views[0].id ? null : value }, { replace: true })}
          />
        )}
      </div>
      {roster.isPending ? (
        <TableSkeleton rows={6} />
      ) : roster.isError ? (
        <ErrorMessage error={roster.error} onRetry={() => void roster.refetch()} />
      ) : rows.length === 0 ? (
        <EmptyState title="No player stats for this season" />
      ) : (
        <StatTable
          caption={`${label} roster`}
          rows={rows}
          getRowId={(line) => line.player.slug}
          leading={rosterColumns}
          fields={columns}
          sort={sortControl}
        />
      )}
    </section>
  );
}

/** The team's record in every season: a win-percentage trend plus the exact numbers. */
function History({ abbreviation, current }: { abbreviation: string; current: string }) {
  const { league } = useLeague();
  const history = useQuery(queries.teamHistory(league.code, abbreviation));

  if (history.isPending) {
    return <Loading label="Loading history…" />;
  }
  if (history.isError) {
    return <ErrorMessage error={history.error} onRetry={() => void history.refetch()} />;
  }

  const oldestFirst = [...history.data].reverse();
  const points = oldestFirst.map((record) => ({
    season: record.season,
    stats: { win_share: winShare(record) },
  }));

  return (
    <Card title="Season by season">
      <div className="space-y-4">
        {points.length > 1 && (
          <TrendChart field={winShareField} series={[{ id: abbreviation, label: abbreviation, points }]} />
        )}
        <table className="w-full text-sm">
          <caption className="sr-only">Record by season</caption>
          <thead className="text-xs text-muted uppercase">
            <tr>
              <th scope="col" className="pb-2 text-left font-medium">
                Season
              </th>
              <th scope="col" className="pb-2 text-left font-medium">
                Conference
              </th>
              <th scope="col" className="pb-2 text-right font-medium">
                Record
              </th>
              <th scope="col" className="pb-2 text-right font-medium">
                <abbr title={winShareField.label} className="no-underline">
                  PCT
                </abbr>
              </th>
            </tr>
          </thead>
          <tbody>
            {history.data.map((record) => {
              const selected = record.season === current;
              return (
                <tr
                  key={record.season}
                  aria-current={selected ? 'true' : undefined}
                  className={`border-t border-line ${selected ? 'font-semibold' : ''}`}
                >
                  <td className="py-1.5">
                    <Link
                      to={`/${league.code}/teams/${abbreviation}?season=${encodeURIComponent(record.season)}`}
                      className="hover:text-accent hover:underline"
                    >
                      {record.season}
                    </Link>
                  </td>
                  <td className="py-1.5">{record.conferenceName ?? '—'}</td>
                  <td className="py-1.5 text-right tabular-nums">{formatRecord(record)}</td>
                  <td className="py-1.5 text-right tabular-nums">
                    {formatStat(winShare(record), 'PERCENTAGE', { unit: true })}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </Card>
  );
}
