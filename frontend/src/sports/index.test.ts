import { basketballFields, fakeballFields } from '../test/fixtures';
import { ALL_STATS_VIEW, chartableFields, statViewsFor } from './index';
import { describe, expect, it } from 'vitest';

describe('statViewsFor', () => {
  it('offers the sport’s column sets, keeping only fields the API exposes', () => {
    const views = statViewsFor('basketball', basketballFields.fields);

    expect(views.map((view) => view.id)).toEqual(['per-game', 'totals', 'shooting']);
    expect(views[0].fields.map((field) => field.key)).toEqual(['games', 'mpg', 'ppg', 'rpg', 'fg3_pct']);
  });

  it('falls back to every field for a sport with no presentation hints', () => {
    const views = statViewsFor('fakeball', fakeballFields.fields);

    expect(views).toHaveLength(1);
    expect(views[0].id).toBe(ALL_STATS_VIEW);
    expect(views[0].fields).toEqual(fakeballFields.fields);
  });
});

it('charts rates and averages rather than raw totals', () => {
  expect(chartableFields(basketballFields.fields).map((field) => field.key)).toEqual([
    'mpg',
    'ppg',
    'rpg',
    'fg3_pct',
  ]);
});
