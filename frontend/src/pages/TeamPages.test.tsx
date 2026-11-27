import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { standings } from '../test/fixtures';
import { renderApp } from '../test/renderApp';
import { API, server } from '../test/server';

describe('TeamsPage', () => {
  it('groups teams by conference with their records', async () => {
    renderApp('/wnba/teams');

    const east = await screen.findByRole('region', { name: 'Eastern Conference' });
    const harbor = within(east).getByRole('link', { name: /Harbor City Hurricanes/ });
    expect(harbor).toHaveAttribute('href', '/wnba/teams/HBR');
    expect(harbor).toHaveTextContent('31–13');
    expect(screen.getByRole('region', { name: 'Western Conference' })).toHaveTextContent('Mesa Vista Suns');
  });

  it('carries the chosen season into team links', async () => {
    const { router } = renderApp('/wnba/teams');

    await screen.findByRole('option', { name: '2024' });
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Season' }), '2024');

    await waitFor(() => expect(router.state.location.search).toBe('?season=2024'));
    expect(await screen.findByRole('link', { name: /Harbor City Hurricanes/ })).toHaveAttribute(
      'href',
      '/wnba/teams/HBR?season=2024',
    );
  });
});

describe('TeamPage', () => {
  it('shows the record and where the team stands', async () => {
    renderApp('/wnba/teams/HBR');

    expect(
      await screen.findByRole('heading', { level: 1, name: 'Harbor City Hurricanes' }),
    ).toBeInTheDocument();
    expect(screen.getByText('31–13')).toBeInTheDocument();
    expect(screen.getByText(/2nd in Eastern Conference/)).toBeInTheDocument();
  });

  it('lists the roster by the headline stat and re-sorts on click, in the URL', async () => {
    const { router } = renderApp('/wnba/teams/HBR');

    const roster = await screen.findByRole('table', { name: '2025 roster' });
    const names = () =>
      within(roster)
        .getAllByRole('link')
        .map((link) => link.textContent);
    expect(names()).toEqual(['Casey Okonkwo', 'Avery Reyes', 'Dana Yarborough']);

    await userEvent.click(within(roster).getByRole('button', { name: /GP/ }));

    await waitFor(() => expect(router.state.location.search).toBe('?sort=games'));
    expect(names()).toEqual(['Dana Yarborough', 'Casey Okonkwo', 'Avery Reyes']);
  });

  it('shows the record in every season, linking to each', async () => {
    renderApp('/wnba/teams/HBR');

    const history = await screen.findByRole('table', { name: 'Record by season' });
    const rows = within(history).getAllByRole('row').slice(1);
    expect(rows.map((row) => within(row).getAllByRole('cell')[0]?.textContent)).toEqual([
      '2025',
      '2024',
      '2023',
    ]);
    expect(within(rows[1] as HTMLElement).getByRole('link', { name: '2024' })).toHaveAttribute(
      'href',
      '/wnba/teams/HBR?season=2024',
    );
    expect(rows[1]).toHaveTextContent('24–16');
    expect(rows[1]).toHaveTextContent('60.0%');
  });

  it('shows a not-found page for a team that did not play', async () => {
    renderApp('/wnba/teams/NOPE');
    expect(await screen.findByRole('heading', { name: /couldn't find that team/i })).toBeInTheDocument();
  });
});

describe('StandingsPage', () => {
  it('shows each group with the sport’s columns and links to teams', async () => {
    renderApp('/wnba/standings');

    const table = await screen.findByRole('table', { name: /Eastern Conference standings/ });
    expect(
      within(table)
        .getAllByRole('columnheader')
        .map((th) => th.textContent),
    ).toEqual(['#', 'Team', 'W', 'L']);
    expect(within(table).getByRole('link', { name: 'Harbor City Hurricanes' })).toHaveAttribute(
      'href',
      '/wnba/teams/HBR',
    );
  });

  it('loads another season through the URL', async () => {
    const seasons: (string | null)[] = [];
    server.use(
      http.get(`${API}/leagues/:league/standings`, ({ request }) => {
        seasons.push(new URL(request.url).searchParams.get('season'));
        return HttpResponse.json(standings);
      }),
    );
    const { router } = renderApp('/wnba/standings');

    await screen.findByRole('option', { name: '2024' });
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Season' }), '2024');

    await waitFor(() => expect(router.state.location.search).toBe('?season=2024'));
    await waitFor(() => expect(seasons.at(-1)).toBe('2024'));
  });
});
