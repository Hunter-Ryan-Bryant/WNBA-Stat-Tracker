import { useQuery } from '@tanstack/react-query';
import { useId, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router';
import { isNotFound } from '../api/client';
import { queries } from '../api/queries';
import type { PlayerDetail, PlayerLeague, StatValues } from '../api/types';
import { NotFound } from '../app/NotFound';
import { Card, Segmented, SelectField } from '../components/controls';
import { ErrorMessage, Loading } from '../components/states';
import { StatTable, type LeadingColumn } from '../components/StatTable';
import { TrendChart } from '../components/TrendChart';
import { ageOn, formatCoverage, formatDate, formatHeight, formatTeams } from '../lib/format';
import { useSearchParamsState } from '../lib/useSearchParamsState';
import { useDocumentTitle } from '../lib/useDocumentTitle';
import { chartableFields, statViewsFor } from '../sports';

/** One row of the season table: a season, a team stint within a traded season, or the career line. */
interface SeasonRow {
  id: string;
  kind: 'season' | 'stint' | 'career';
  label: string;
  team: string;
  position: string | null;
  stats: StatValues;
}

const leading: LeadingColumn<SeasonRow>[] = [
  { id: 'season', header: 'Season', sticky: true, cell: (row) => row.label },
  { id: 'team', header: 'Team', cell: (row) => row.team },
  { id: 'position', header: 'Pos', cell: (row) => row.position ?? '—', hideOnMobile: true },
];

const rowClass = (row: SeasonRow) =>
  row.kind === 'stint'
    ? 'bg-row-alt! text-muted'
    : row.kind === 'career'
      ? 'border-t-2 border-t-line font-semibold'
      : undefined;

const plural = (count: number, noun: string) => `${count} ${noun}${count === 1 ? '' : 's'}`;

/** Seasons newest-last, each traded season followed by its per-team stints, then the career line. */
function toRows(section: PlayerLeague, coverage: string | null): SeasonRow[] {
  const rows: SeasonRow[] = [];
  for (const season of section.seasons) {
    rows.push({
      id: season.season,
      kind: 'season',
      label: season.season,
      team: season.stints.length > 1 ? `${season.stints.length} teams` : formatTeams(season.teams),
      position: season.position,
      stats: season.stats,
    });
    if (season.stints.length > 1) {
      season.stints.forEach((stint, index) =>
        rows.push({
          id: `${season.season}-${index}`,
          kind: 'stint',
          label: '',
          team: stint.team,
          position: stint.position,
          stats: stint.stats,
        }),
      );
    }
  }
  if (section.career) {
    rows.push({
      id: 'career',
      kind: 'career',
      label: coverage ? `Career (${coverage})` : 'Career',
      team: plural(section.career.seasonsPlayed ?? section.seasons.length, 'season'),
      position: null,
      stats: section.career.stats,
    });
  }
  return rows;
}

export function PlayerPage() {
  const { slug = '' } = useParams();
  const player = useQuery(queries.player(slug));
  const [params, update] = useSearchParamsState();
  useDocumentTitle(player.data?.displayName);

  if (player.isPending) {
    return <Loading label="Loading player…" />;
  }
  if (player.isError) {
    return isNotFound(player.error) ? (
      <NotFound what="player" />
    ) : (
      <ErrorMessage error={player.error} onRetry={() => void player.refetch()} />
    );
  }

  const sections = player.data.leagues;
  const section = sections.find((s) => s.league === params.get('league')) ?? sections[0];

  return (
    <div className="space-y-6">
      <Bio player={player.data} latest={sections[0]} />
      {sections.length > 1 && (
        <Segmented
          label="League"
          value={section?.league ?? ''}
          options={sections.map((s) => ({ value: s.league, label: s.leagueName }))}
          onChange={(league) =>
            update({ league: league === sections[0]?.league ? null : league }, { replace: true })
          }
        />
      )}
      {section ? (
        <LeagueSection
          key={section.league}
          section={section}
          playerName={player.data.displayName}
          playerSlug={player.data.slug}
        />
      ) : (
        <p className="text-muted">No stats recorded yet.</p>
      )}
    </div>
  );
}

function Bio({ player, latest }: { player: PlayerDetail; latest: PlayerLeague | undefined }) {
  const lastSeason = latest?.seasons.at(-1);
  const facts: [string, string][] = [];
  const height = formatHeight(player.heightInches);
  if (lastSeason?.position) facts.push(['Position', lastSeason.position]);
  if (height) facts.push(['Height', height]);
  if (player.birthDate)
    facts.push(['Born', `${formatDate(player.birthDate)} (age ${ageOn(player.birthDate)})`]);
  if (player.college) facts.push(['College', player.college]);
  if (player.country) facts.push(['Country', player.country]);

  return (
    <header>
      {lastSeason && (
        <p className="text-sm font-medium text-accent">
          {formatTeams(lastSeason.teams)} · {lastSeason.season}
        </p>
      )}
      <h1 className="mt-1 text-3xl font-bold tracking-tight">{player.displayName}</h1>
      {facts.length > 0 && (
        <dl className="mt-3 flex flex-wrap gap-x-8 gap-y-2 text-sm">
          {facts.map(([term, value]) => (
            <div key={term}>
              <dt className="text-xs text-muted">{term}</dt>
              <dd className="font-medium">{value}</dd>
            </div>
          ))}
        </dl>
      )}
    </header>
  );
}

/** A player's seasons in one league: table plus trend chart, both driven by that league's fields. */
function LeagueSection({
  section,
  playerName,
  playerSlug,
}: {
  section: PlayerLeague;
  playerName: string;
  playerSlug: string;
}) {
  const fields = useQuery(queries.fields(section.league));
  const [viewId, setViewId] = useState<string>();
  const [chartKey, setChartKey] = useState<string>();
  const headingId = useId();

  const coverage = formatCoverage(section.coverage);
  const rows = useMemo(() => toRows(section, coverage), [section, coverage]);

  if (fields.isPending) {
    return <Loading />;
  }
  if (fields.isError) {
    return <ErrorMessage error={fields.error} onRetry={() => void fields.refetch()} />;
  }

  const views = statViewsFor(fields.data.sport, fields.data.fields);
  const view = views.find((v) => v.id === viewId) ?? views[0];
  const chartable = chartableFields(fields.data.fields);
  const chartField =
    chartable.find((f) => f.key === chartKey) ??
    chartable.find((f) => f.key === fields.data.defaultSort) ??
    chartable[0];

  return (
    <section aria-labelledby={headingId} className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 id={headingId} className="text-xl font-semibold">
          {section.leagueName} · Regular season
        </h2>
        <Link
          to={`/${section.league}/compare?players=${playerSlug}`}
          className="rounded-md border border-line px-3 py-1.5 text-sm hover:border-accent hover:text-accent"
        >
          Compare with…
        </Link>
        {views.length > 1 && (
          <Segmented
            label="Columns"
            value={view.id}
            options={views.map((v) => ({ value: v.id, label: v.label }))}
            onChange={setViewId}
          />
        )}
      </div>

      <div className="space-y-2">
        <StatTable
          caption={`${playerName}'s ${section.leagueName} seasons`}
          rows={rows}
          getRowId={(row) => row.id}
          leading={leading}
          fields={view.fields}
          rowClassName={rowClass}
          striped={false}
        />
        {coverage && (
          <p className="text-xs text-muted">
            Career totals cover {coverage} only: the seasons in this dataset, not necessarily the player’s
            whole career.
          </p>
        )}
      </div>

      {chartField && section.seasons.length > 1 && (
        <Card
          title={`${chartField.label} by season`}
          action={
            <SelectField
              label="Stat"
              width="w-56"
              value={chartField.key}
              options={chartable.map((f) => ({ value: f.key, label: f.label }))}
              onChange={setChartKey}
            />
          }
        >
          <TrendChart
            field={chartField}
            series={[{ id: section.league, label: playerName, points: section.seasons }]}
          />
        </Card>
      )}
    </section>
  );
}
