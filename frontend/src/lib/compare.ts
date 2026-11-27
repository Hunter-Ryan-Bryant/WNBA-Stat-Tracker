/**
 * Which of the compared values are best, as a set of indices. Ties share the mark; missing values
 * never win; and nothing is marked unless at least two values can actually be compared.
 */
export function bestPlayers(
  values: readonly (number | null | undefined)[],
  higherIsBetter: boolean,
): Set<number> {
  const present = values.flatMap((value, index) =>
    value === null || value === undefined ? [] : [{ value, index }],
  );
  if (present.length < 2) {
    return new Set();
  }
  const best = higherIsBetter
    ? Math.max(...present.map((p) => p.value))
    : Math.min(...present.map((p) => p.value));
  return new Set(present.filter((p) => p.value === best).map((p) => p.index));
}
