import type { StatField } from '../api/types';
import { basketball } from './basketball';

/**
 * Optional, presentation-only hints for a sport. Everything else (labels, formats, which stats
 * exist, standings columns) comes from the API's field metadata, so a sport with no entry here
 * still renders fully, just with one "All stats" view.
 */
export interface SportPresentation {
  /** Named column sets for stat tables, e.g. per-game vs totals. Unknown keys are ignored. */
  statViews: { id: string; label: string; keys: string[] }[];
}

const presentations: Record<string, SportPresentation> = { basketball };

export interface StatView {
  id: string;
  label: string;
  fields: StatField[];
}

export const ALL_STATS_VIEW = 'all';

/** The column sets to offer for a sport, resolved against the fields the API actually exposes. */
export function statViewsFor(sport: string, fields: StatField[]): [StatView, ...StatView[]] {
  const byKey = new Map(fields.map((field) => [field.key, field]));
  const views = (presentations[sport]?.statViews ?? [])
    .map((view) => ({
      id: view.id,
      label: view.label,
      fields: view.keys.flatMap((key) => byKey.get(key) ?? []),
    }))
    .filter((view) => view.fields.length > 0);
  const [first, ...rest] = views;
  return first ? [first, ...rest] : [{ id: ALL_STATS_VIEW, label: 'All stats', fields }];
}

/** Fields worth charting over time: rates and averages rather than raw totals. */
export function chartableFields(fields: StatField[]): StatField[] {
  const rates = fields.filter((field) => field.kind === 'PER_GAME' || field.kind === 'PERCENTAGE');
  return rates.length > 0 ? rates : fields;
}
