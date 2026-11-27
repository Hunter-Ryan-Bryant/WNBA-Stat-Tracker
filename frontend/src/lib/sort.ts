import type { StatValues } from '../api/types';

/**
 * Sorts stat rows by one stat on the client, for small lists the API returns unpaged (a roster).
 * Missing values always sort last, whichever the direction, matching the API's NULLS LAST.
 */
export function sortRows<T extends { stats: StatValues }>(
  rows: readonly T[],
  key: string,
  desc: boolean,
): T[] {
  return [...rows].sort((a, b) => {
    const x = a.stats[key] ?? null;
    const y = b.stats[key] ?? null;
    if (x === null || y === null) {
      return x === y ? 0 : x === null ? 1 : -1;
    }
    return desc ? y - x : x - y;
  });
}
