import type { Coverage, StatKind } from '../api/types';

const EMPTY = '—';
const integer = new Intl.NumberFormat('en-US', { maximumFractionDigits: 0 });
const oneDecimal = new Intl.NumberFormat('en-US', { minimumFractionDigits: 1, maximumFractionDigits: 1 });

/**
 * Formats a stat value by its field kind, so any sport's stats display correctly without
 * sport-specific code. Percentages arrive as fractions (0.408) and display as 40.8.
 */
export function formatStat(
  value: number | null | undefined,
  kind: StatKind,
  options: { unit?: boolean } = {},
): string {
  if (value === null || value === undefined || Number.isNaN(value)) {
    return EMPTY;
  }
  switch (kind) {
    case 'COUNT':
      return integer.format(value);
    case 'DECIMAL':
    case 'PER_GAME':
      return oneDecimal.format(value);
    case 'PERCENTAGE':
      return oneDecimal.format(value * 100) + (options.unit ? '%' : '');
  }
}

/** 71 → 5′11″ */
export function formatHeight(inches: number | null): string | null {
  if (inches === null) {
    return null;
  }
  return `${Math.floor(inches / 12)}′${inches % 12}″`;
}

/** "1999-09-05" → "Sep 5, 1999". Parsed as a calendar date, not a UTC instant. */
export function formatDate(isoDate: string): string {
  const [year = 0, month = 1, day = 1] = isoDate.split('-').map(Number);
  return new Date(year, month - 1, day).toLocaleDateString('en-US', {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  });
}

/** Whole years between a birth date and `today`. */
export function ageOn(isoDate: string, today: Date = new Date()): number {
  const [year = 0, month = 1, day = 1] = isoDate.split('-').map(Number);
  let age = today.getFullYear() - year;
  const beforeBirthday =
    today.getMonth() + 1 < month || (today.getMonth() + 1 === month && today.getDate() < day);
  if (beforeBirthday) {
    age -= 1;
  }
  return age;
}

/** "2023–2025", or a single season, or null if the league has no data. */
export function formatCoverage(coverage: Coverage): string | null {
  const { fromSeason, toSeason } = coverage;
  if (fromSeason === null || toSeason === null) {
    return null;
  }
  return fromSeason === toSeason ? fromSeason : `${fromSeason}–${toSeason}`;
}

export function formatTeams(teams: string[]): string {
  return teams.length ? teams.join(' / ') : EMPTY;
}

/** "31–13", or "10–5–2" when the sport records ties. */
export function formatRecord(record: { wins: number; losses: number; ties: number | null }): string {
  return [record.wins, record.losses, ...(record.ties === null ? [] : [record.ties])].join('–');
}

/** Wins as a share of decided games; null before any game has been played. */
export function winShare(record: { wins: number; losses: number }): number | null {
  const games = record.wins + record.losses;
  return games === 0 ? null : record.wins / games;
}

/** 1 → "1st", 2 → "2nd", 11 → "11th", 23 → "23rd". */
export function ordinal(n: number): string {
  const teen = n % 100 >= 11 && n % 100 <= 13;
  const suffix = teen ? 'th' : (['th', 'st', 'nd', 'rd'][n % 10] ?? 'th');
  return `${n}${suffix}`;
}
