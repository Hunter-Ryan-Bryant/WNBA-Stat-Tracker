import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import type { StatField, StatValues } from '../api/types';
import { formatStat } from '../lib/format';

const tickNumber = new Intl.NumberFormat('en-US', { maximumFractionDigits: 2 });

interface TrendChartProps {
  field: StatField;
  points: { season: string; stats: StatValues }[];
}

/**
 * One stat across seasons. A single series, so no legend: the surrounding heading names it.
 * The season table beside it is the accessible, exact-value view of the same numbers.
 */
export function TrendChart({ field, points }: TrendChartProps) {
  const data = points.map((point) => ({ season: point.season, value: point.stats[field.key] ?? null }));
  const format = (value: number) => formatStat(value, field.kind, { unit: true });
  // Axis ticks can fall between display decimals (12.25); never round a tick to a misleading label.
  const formatTick = (value: number) =>
    field.kind === 'PERCENTAGE' ? `${tickNumber.format(value * 100)}%` : tickNumber.format(value);

  return (
    <div className="h-64 text-muted" role="img" aria-label={`${field.label} by season`}>
      <ResponsiveContainer width="100%" height="100%">
        <LineChart data={data} margin={{ top: 12, right: 16, bottom: 4, left: 0 }}>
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
            domain={['auto', 'auto']}
          />
          <Tooltip
            cursor={{ stroke: 'var(--muted)', strokeDasharray: '3 3' }}
            formatter={(value) => [typeof value === 'number' ? format(value) : '—', field.abbreviation]}
            contentStyle={{
              background: 'var(--card)',
              border: '1px solid var(--line)',
              borderRadius: 8,
              color: 'var(--ink)',
              fontSize: 13,
            }}
            labelStyle={{ color: 'var(--muted)' }}
          />
          <Line
            type="linear"
            dataKey="value"
            name={field.label}
            stroke="var(--chart-1)"
            strokeWidth={2}
            dot={{ r: 4, fill: 'var(--chart-1)', stroke: 'var(--card)', strokeWidth: 2 }}
            activeDot={{ r: 6, stroke: 'var(--card)', strokeWidth: 2 }}
            connectNulls={false}
            isAnimationActive={false}
          />
        </LineChart>
      </ResponsiveContainer>
    </div>
  );
}
