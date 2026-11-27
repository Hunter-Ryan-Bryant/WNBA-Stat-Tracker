/**
 * Evenly spaced, round axis ticks (steps of 1, 2, 2.5 or 5 × 10ⁿ) spanning [min, max], so the axis
 * reads 12, 13, 14 rather than 11.9, 12.6, 13.3. Empty when there is nothing to plot.
 */
export function niceTicks(min: number, max: number, target = 5): number[] {
  if (!Number.isFinite(min) || !Number.isFinite(max)) {
    return [];
  }
  const span = max - min || Math.abs(max) || 1;
  const rough = span / (target - 1);
  const magnitude = 10 ** Math.floor(Math.log10(rough));
  const step = ([1, 2, 2.5, 5, 10].find((m) => m * magnitude >= rough) ?? 10) * magnitude;
  const start = Math.floor(min / step) * step;
  const end = Math.ceil(max / step) * step;
  const ticks: number[] = [];
  for (let tick = start; tick <= end + step / 2; tick += step) {
    ticks.push(Number(tick.toFixed(10)));
  }
  return ticks.length > 1 ? ticks : [start - step, start, start + step];
}
