import { describe, expect, it } from 'vitest';
import type { StatValues } from '../api/types';
import { bestPlayers } from './compare';
import { formatRecord, ordinal, winShare } from './format';
import { sortRows } from './sort';
import { niceTicks } from './ticks';

describe('bestPlayers', () => {
  it('marks the highest value when higher is better, and the lowest when it is not', () => {
    expect(bestPlayers([12.4, 14.6, 3.6], true)).toEqual(new Set([1]));
    expect(bestPlayers([1.9, 2.2, 0.7], false)).toEqual(new Set([2]));
  });

  it('lets ties share the mark', () => {
    expect(bestPlayers([0.5, 0.2, 0.5], true)).toEqual(new Set([0, 2]));
  });

  it('ignores missing values and marks nothing without two values to compare', () => {
    expect(bestPlayers([null, 3.1, 2.0], true)).toEqual(new Set([1]));
    expect(bestPlayers([null, 3.1, undefined], true)).toEqual(new Set());
    expect(bestPlayers([], true)).toEqual(new Set());
  });
});

describe('sortRows', () => {
  const rows: { stats: StatValues }[] = [
    { stats: { ppg: 10 } },
    { stats: { ppg: null } },
    { stats: { ppg: 15 } },
    { stats: {} },
  ];

  it('sorts either way with missing values last', () => {
    expect(sortRows(rows, 'ppg', true).map((r) => r.stats.ppg ?? null)).toEqual([15, 10, null, null]);
    expect(sortRows(rows, 'ppg', false).map((r) => r.stats.ppg ?? null)).toEqual([10, 15, null, null]);
  });

  it('leaves the input untouched', () => {
    sortRows(rows, 'ppg', true);
    expect(rows[0]?.stats.ppg).toBe(10);
  });
});

describe('niceTicks', () => {
  it('spans the data with round steps', () => {
    expect(niceTicks(11.9, 14.7)).toEqual([11, 12, 13, 14, 15]);
    expect(niceTicks(0.355, 0.381)).toEqual([0.35, 0.36, 0.37, 0.38, 0.39]);
  });

  it('still draws an axis for a flat line or a single value', () => {
    expect(niceTicks(12, 12).length).toBeGreaterThan(1);
  });

  it('is empty when there is nothing to plot', () => {
    expect(niceTicks(Infinity, -Infinity)).toEqual([]);
  });
});

describe('team records', () => {
  it('formats wins and losses, plus ties for sports that have them', () => {
    expect(formatRecord({ wins: 31, losses: 13, ties: null })).toBe('31–13');
    expect(formatRecord({ wins: 10, losses: 5, ties: 2 })).toBe('10–5–2');
  });

  it('computes win share, undefined before any game', () => {
    expect(winShare({ wins: 30, losses: 10 })).toBe(0.75);
    expect(winShare({ wins: 0, losses: 0 })).toBeNull();
  });

  it('writes ordinals', () => {
    expect([1, 2, 3, 4, 11, 12, 13, 21, 22, 103].map(ordinal)).toEqual([
      '1st',
      '2nd',
      '3rd',
      '4th',
      '11th',
      '12th',
      '13th',
      '21st',
      '22nd',
      '103rd',
    ]);
  });
});
