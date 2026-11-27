import { ageOn, formatCoverage, formatDate, formatHeight, formatStat, formatTeams } from './format';
import { describe, expect, it } from 'vitest';

describe('formatStat', () => {
  it('formats each field kind', () => {
    expect(formatStat(1234, 'COUNT')).toBe('1,234');
    expect(formatStat(1180.66, 'DECIMAL')).toBe('1,180.7');
    expect(formatStat(12, 'PER_GAME')).toBe('12.0');
    expect(formatStat(0.4083, 'PERCENTAGE')).toBe('40.8');
    expect(formatStat(0.4083, 'PERCENTAGE', { unit: true })).toBe('40.8%');
  });

  it('shows a dash for undefined stats such as 3P% with no attempts', () => {
    expect(formatStat(null, 'PERCENTAGE')).toBe('—');
    expect(formatStat(undefined, 'COUNT')).toBe('—');
  });
});

describe('bio formatting', () => {
  it('formats height in feet and inches', () => {
    expect(formatHeight(71)).toBe('5′11″');
    expect(formatHeight(72)).toBe('6′0″');
    expect(formatHeight(null)).toBeNull();
  });

  it('treats birth dates as calendar dates, not UTC instants', () => {
    expect(formatDate('1999-09-05')).toBe('Sep 5, 1999');
  });

  it('counts age in whole years, before and after the birthday', () => {
    expect(ageOn('1999-09-05', new Date(2026, 8, 4))).toBe(26);
    expect(ageOn('1999-09-05', new Date(2026, 8, 5))).toBe(27);
  });
});

describe('formatCoverage', () => {
  it('describes the seasons a league has data for', () => {
    expect(formatCoverage({ fromSeason: '2023', toSeason: '2025' })).toBe('2023–2025');
    expect(formatCoverage({ fromSeason: '2025', toSeason: '2025' })).toBe('2025');
    expect(formatCoverage({ fromSeason: null, toSeason: null })).toBeNull();
  });
});

it('joins a traded player’s teams in stint order', () => {
  expect(formatTeams(['HBR', 'MVS'])).toBe('HBR / MVS');
  expect(formatTeams([])).toBe('—');
});
