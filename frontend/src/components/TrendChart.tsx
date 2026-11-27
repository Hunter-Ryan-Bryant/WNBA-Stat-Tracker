import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import type { StatField } from '../api/types';
import { formatStat } from '../lib/format';
import { niceTicks } from '../lib/ticks';

/** Series colours in fixed order: a series keeps its colour however many are shown. */
const SERIES_COLORS = ['var(--chart-1)', 'var(--chart-2)', 'var(--chart-3)', 'var(--chart-4)'] as const;

const tickNumber = new Intl.NumberFormat('en-US', { maximumFractionDigits: 2 });

export interface TrendPoint {
  season: string;
  stats: Record<string, number | null>;
}

export interface TrendSeries {
  id: string;
  label: string;
  points: TrendPoint[];
}

interface TrendChartProps {
  field: StatField;
  series: TrendSeries[];
}

/**
 * One stat across seasons, for one to four series (players, teams). A single series needs no
 * legend: the surrounding heading names it. Several get a legend plus a label at the end of each
 * line, so identity never depends on colour alone. Exact values live in the table beside it.
 */
export function TrendChart({ field, series }: TrendChartProps) {
  const shown = series.slice(0, SERIES_COLORS.length);
  const seasons = [...new Set(shown.flatMap((s) => s.points.map((p) => p.season)))].sort();
  const data = seasons.map((season) => {
    const row: Record<string, string | number | null> = { season };
    for (const s of shown) {
      row[s.id] = s.points.find((p) => p.season === season)?.stats[field.key] ?? null;
    }
    return row;
  });
  const multi = shown.length > 1;
  const values = data
    .flatMap((row) => shown.map((s) => row[s.id]))
    .filter((v): v is number => typeof v === 'number');
  const ticks = niceTicks(Math.min(...values), Math.max(...values));
  const [lowest] = ticks;
  const highest = ticks.at(-1);
  const domain: [number, number] | ['auto', 'auto'] =
    lowest !== undefined && highest !== undefined ? [lowest, highest] : ['auto', 'auto'];

  const format = (value: number) => formatStat(value, field.kind, { unit: true });
  // Axis ticks can fall between display decimals (12.25); never round a tick to a misleading label.
  const formatTick = (value: number) =>
    field.kind === 'PERCENTAGE' ? `${tickNumber.format(value * 100)}%` : tickNumber.format(value);

  return (
    <figure className="space-y-3">
      {multi && (
        <ul className="flex flex-wrap gap-x-5 gap-y-1 text-sm" aria-label="Legend">
          {shown.map((s, i) => (
            <li key={s.id} className="flex items-center gap-2">
              <span
                aria-hidden="true"
                className="h-0.5 w-4 rounded"
                style={{ background: SERIES_COLORS[i] }}
              />
              {s.label}
            </li>
          ))}
        </ul>
      )}
      <div
        className="h-64 text-muted"
        role="img"
        aria-label={`${field.label} by season${multi ? ` for ${shown.map((s) => s.label).join(', ')}` : ''}`}
      >
        <ResponsiveContainer width="100%" height="100%">
          <LineChart data={data} margin={{ top: 12, right: multi ? 72 : 16, bottom: 4, left: 0 }}>
            <CartesianGrid vertical={false} stroke="var(--chart-grid)" />
            <XAxis
              dataKey="season"
              padding={{ left: 24, right: 24 }}
              tickLine={false}
              axisLine={{ stroke: 'var(--chart-grid)' }}
              tick={{ fill: 'currentColor', fontSize: 12 }}
            />
            <YAxis
              width={48}
              tickLine={false}
              axisLine={false}
              tick={{ fill: 'currentColor', fontSize: 12 }}
              tickFormatter={formatTick}
              ticks={ticks}
              domain={domain}
            />
            <Tooltip
              cursor={{ stroke: 'var(--muted)', strokeDasharray: '3 3' }}
              formatter={(value, name) => [typeof value === 'number' ? format(value) : '—', name]}
              contentStyle={{
                background: 'var(--card)',
                border: '1px solid var(--line)',
                borderRadius: 8,
                color: 'var(--ink)',
                fontSize: 13,
              }}
              labelStyle={{ color: 'var(--muted)' }}
            />
            {shown.map((s, i) => {
              const color = SERIES_COLORS[i];
              const lastIndex = data.findLastIndex((row) => row[s.id] !== null);
              return (
                <Line
                  key={s.id}
                  type="linear"
                  dataKey={s.id}
                  name={multi ? s.label : field.abbreviation}
                  stroke={color}
                  strokeWidth={2}
                  dot={{ r: 4, fill: color, stroke: 'var(--card)', strokeWidth: 2 }}
                  activeDot={{ r: 6, stroke: 'var(--card)', strokeWidth: 2 }}
                  connectNulls={false}
                  isAnimationActive={false}
                  label={
                    multi
                      ? ({ x, y, index }: { x?: number | string; y?: number | string; index?: number }) =>
                          index === lastIndex ? (
                            <text x={Number(x) + 10} y={Number(y)} dy={4} fontSize={12} fill="var(--ink)">
                              {shortName(s.label)}
                            </text>
                          ) : (
                            <g />
                          )
                      : undefined
                  }
                />
              );
            })}
          </LineChart>
        </ResponsiveContainer>
      </div>
    </figure>
  );
}

/** "Jordan Abernathy" → "Abernathy": end-of-line labels must stay short. */
function shortName(label: string): string {
  return label.split(' ').at(-1) ?? label;
}
