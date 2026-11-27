import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { rankedLine, statsPage } from '../test/fixtures';
import { renderApp } from '../test/renderApp';
import { API, server } from '../test/server';
import { describe, expect, it } from 'vitest';

/** Records the query string of every stats request. */
function captureStatsRequests() {
  const requests: URLSearchParams[] = [];
  server.use(
    http.get(`${API}/leagues/:league/stats/players`, ({ request }) => {
      const params = new URL(request.url).searchParams;
      requests.push(params);
      return HttpResponse.json(
        statsPage([rankedLine(1, 'wren-castellanos', 'Wren Castellanos', { ppg: 17.6, rpg: 7.9 })], {
          sort: params.get('sort') ?? 'ppg',
        }),
      );
    }),
  );
  return requests;
}

describe('StatsPage', () => {
  it('lists ranked players with links to their profiles', async () => {
    renderApp('/wnba/stats');

    const table = await screen.findByRole('table');
    const rows = within(table).getAllByRole('row');
    expect(rows).toHaveLength(3);
    const [, first, second] = rows as [HTMLElement, HTMLElement, HTMLElement];
    expect(within(first).getByRole('link', { name: 'Wren Castellanos' })).toHaveAttribute(
      'href',
      '/players/wren-castellanos',
    );
    // Harper Drummond has no 3P attempts: shown as a dash, not 0.0.
    expect(within(second).getAllByRole('cell').at(-1)).toHaveTextContent('—');
    expect(screen.getByText(/qualifying minimum for this stat/i)).toBeInTheDocument();
  });

  it('sorts by the clicked column through the URL and the API', async () => {
    const requests = captureStatsRequests();
    const { router } = renderApp('/wnba/stats');

    await userEvent.click(await screen.findByRole('button', { name: /RPG/ }));

    await waitFor(() => expect(router.state.location.search).toBe('?sort=rpg'));
    await waitFor(() => expect(requests.at(-1)?.get('sort')).toBe('rpg'));
    expect(requests.at(-1)?.get('dir')).toBe('desc');
    expect(await screen.findByRole('columnheader', { name: /RPG/ })).toHaveAttribute(
      'aria-sort',
      'descending',
    );
  });

  it('turns filters into API parameters', async () => {
    const requests = captureStatsRequests();
    const { router } = renderApp('/wnba/stats?page=2');

    await userEvent.selectOptions(await screen.findByRole('combobox', { name: 'Position' }), 'F');
    await userEvent.click(screen.getByRole('checkbox', { name: /qualified players only/i }));

    await waitFor(() => expect(router.state.location.search).toBe('?position=F&qualified=false'));
    await waitFor(() => {
      const last = requests.at(-1);
      expect(last?.get('position')).toBe('F');
      expect(last?.get('qualified')).toBe('false');
      expect(last?.get('page')).toBe('0');
    });
  });

  it('switches to career scope, which has no team filter', async () => {
    const requests = captureStatsRequests();
    renderApp('/wnba/stats?team=HBR');

    await userEvent.click(await screen.findByRole('radio', { name: 'Career' }));

    await waitFor(() => expect(requests.at(-1)?.get('scope')).toBe('CAREER'));
    expect(requests.at(-1)?.has('team')).toBe(false);
    expect(screen.queryByRole('combobox', { name: 'Team' })).not.toBeInTheDocument();
  });

  it('explains when nothing matches', async () => {
    server.use(http.get(`${API}/leagues/:league/stats/players`, () => HttpResponse.json(statsPage([]))));
    renderApp('/wnba/stats');
    expect(await screen.findByText('No players match these filters')).toBeInTheDocument();
  });

  it('shows the API’s explanation when a request is rejected', async () => {
    server.use(
      http.get(`${API}/leagues/:league/stats/players`, () =>
        HttpResponse.json({ status: 400, detail: 'Invalid request parameters' }, { status: 400 }),
      ),
    );
    renderApp('/wnba/stats?sort=bogus');
    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid request parameters');
  });
});
