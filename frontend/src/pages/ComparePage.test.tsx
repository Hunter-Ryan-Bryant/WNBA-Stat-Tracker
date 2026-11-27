import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { renderApp } from '../test/renderApp';
import { API, server } from '../test/server';

/** Records every compare request's query string. */
function captureCompareRequests() {
  const requests: URLSearchParams[] = [];
  server.events.on('request:start', ({ request }) => {
    const url = new URL(request.url);
    if (url.pathname.endsWith('/compare')) {
      requests.push(url.searchParams);
    }
  });
  return requests;
}

const PLAYERS = '/wnba/compare?players=jordan-abernathy,hayden-nakamura,emerson-sorensen&season=2024';

describe('ComparePage', () => {
  it('asks for a second player before comparing', async () => {
    const requests = captureCompareRequests();
    renderApp('/wnba/compare?players=jordan-abernathy');

    expect(await screen.findByText('Pick at least two players')).toBeInTheDocument();
    expect(screen.getByRole('list', { name: 'Selected players' })).toHaveTextContent('Jordan Abernathy');
    expect(requests).toHaveLength(0);
  });

  it('adds a player picked from the search suggestions', async () => {
    const { router } = renderApp('/wnba/compare?players=jordan-abernathy');

    const input = await screen.findByRole('combobox', { name: 'Add a player' });
    await userEvent.type(input, 'bla');
    const listbox = await screen.findByRole('listbox', { name: 'Matching players' });
    await within(listbox).findByRole('option', { name: 'Blake Beaumont' });
    // Already-chosen players are not offered again.
    expect(within(listbox).queryByRole('option', { name: 'Jordan Abernathy' })).not.toBeInTheDocument();
    await userEvent.keyboard('{Enter}');

    await waitFor(() =>
      expect(new URLSearchParams(router.state.location.search).get('players')).toBe(
        'jordan-abernathy,blake-beaumont',
      ),
    );
    expect(await screen.findByRole('table')).toBeInTheDocument();
  });

  it('removes a player', async () => {
    const { router } = renderApp(PLAYERS);

    await userEvent.click(await screen.findByRole('button', { name: 'Remove Hayden Nakamura' }));

    await waitFor(() =>
      expect(new URLSearchParams(router.state.location.search).get('players')).toBe(
        'jordan-abernathy,emerson-sorensen',
      ),
    );
  });

  it('puts players side by side, marking the best value in each row', async () => {
    renderApp(PLAYERS);

    const table = await screen.findByRole('table');
    expect(
      within(table)
        .getAllByRole('columnheader')
        .slice(1)
        .map((th) => within(th).getByRole('link').textContent),
    ).toEqual(['Jordan Abernathy', 'Hayden Nakamura', 'Emerson Sorensen']);

    const ppgRow = within(table).getByRole('row', { name: /PPG/ });
    const [jordan, hayden, emerson] = within(ppgRow).getAllByRole('cell');
    expect(jordan).toHaveTextContent('12.4 (best)');
    expect(emerson).toHaveTextContent('3.6');
    expect(emerson).not.toHaveTextContent('best');
    // Hayden missed 2024: no line, so a dash and a note rather than zeros.
    expect(hayden).toHaveTextContent('—');
    expect(within(table).getByText('No 2024 stats')).toBeInTheDocument();
  });

  it('charts every player’s trend for the chosen stat', async () => {
    renderApp(PLAYERS);
    expect(
      await screen.findByRole('img', {
        name: 'Points per game by season for Jordan Abernathy, Hayden Nakamura, Emerson Sorensen',
      }),
    ).toBeInTheDocument();
  });

  it('compares careers', async () => {
    const requests = captureCompareRequests();
    renderApp('/wnba/compare?players=jordan-abernathy,emerson-sorensen');

    await screen.findByRole('table');
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Season' }), 'career');

    await waitFor(() => expect(requests.at(-1)?.get('season')).toBe('career'));
  });

  it('names players it could not find and offers to drop them', async () => {
    server.use(
      http.get(`${API}/leagues/:league/compare`, () =>
        HttpResponse.json(
          { status: 404, detail: "Player 'ghost' was not found", resource: 'player', key: 'ghost' },
          { status: 404 },
        ),
      ),
    );
    const { router } = renderApp('/wnba/compare?players=jordan-abernathy,ghost');

    expect(await screen.findByRole('alert')).toHaveTextContent("Player 'ghost' was not found");
    await userEvent.click(screen.getByRole('button', { name: 'Remove that player' }));

    await waitFor(() =>
      expect(new URLSearchParams(router.state.location.search).get('players')).toBe('jordan-abernathy'),
    );
  });
});
