import AxeBuilder from '@axe-core/playwright';
import { expect, test } from '@playwright/test';

// Automated WCAG 2.1 A/AA checks with axe on every page, in both colour schemes. Automated checks
// find roughly a third of accessibility problems; keyboard and screen-reader passes cover the rest.

const pages = [
  { name: 'home', path: '/wnba', ready: 'League leaders' },
  { name: 'stats', path: '/wnba/stats', ready: 'Player stats' },
  { name: 'players', path: '/players', ready: 'Players' },
  { name: 'player', path: '/players/jordan-abernathy', ready: 'Jordan Abernathy' },
  { name: 'teams', path: '/wnba/teams', ready: 'Teams' },
  { name: 'team', path: '/wnba/teams/HBR', ready: 'Harbor City Hurricanes' },
  { name: 'standings', path: '/wnba/standings', ready: 'Standings' },
  {
    name: 'compare',
    path: '/wnba/compare?players=jordan-abernathy,emerson-sorensen',
    ready: 'Compare players',
  },
];

for (const colorScheme of ['light', 'dark'] as const) {
  test.describe(`${colorScheme} mode`, () => {
    test.use({ colorScheme });

    for (const { name, path, ready } of pages) {
      test(`${name} has no serious accessibility violations`, async ({ page }) => {
        await page.goto(path);
        await expect(page.getByRole('heading', { name: ready }).first()).toBeVisible();
        await expect(page.getByRole('status')).toHaveCount(0); // finished loading

        const results = await new AxeBuilder({ page })
          .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'])
          .analyze();
        const serious = results.violations
          .filter((v) => v.impact === 'serious' || v.impact === 'critical')
          .map(
            (v) =>
              `${v.id} (${v.impact}): ${v.help}\n    ${v.nodes.map((n) => n.target.join(' ')).join('\n    ')}`,
          );

        expect(serious, serious.join('\n')).toEqual([]);
      });
    }
  });
}
