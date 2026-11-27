import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { playerPage } from '../test/fixtures';
import { renderApp } from '../test/renderApp';
import { API, server } from '../test/server';
import { describe, expect, it } from 'vitest';

describe('PlayersPage', () => {
  it('lists players with the leagues they have played in', async () => {
    renderApp('/players');

    const blake = await screen.findByRole('link', { name: /Blake Beaumont/ });
    expect(blake).toHaveAttribute('href', '/players/blake-beaumont');
    expect(blake).toHaveTextContent('testbb');
    expect(blake).toHaveTextContent('wnba');
  });

  it('searches by name once typing pauses', async () => {
    const queries: (string | null)[] = [];
    server.use(
      http.get(`${API}/players`, ({ request }) => {
        queries.push(new URL(request.url).searchParams.get('q'));
        return HttpResponse.json(playerPage);
      }),
    );
    const { router } = renderApp('/players');

    await userEvent.type(await screen.findByRole('searchbox', { name: /search by name/i }), 'jor');

    await waitFor(() => expect(router.state.location.search).toBe('?q=jor'));
    await waitFor(() => expect(queries.at(-1)).toBe('jor'));
    // Debounced: no request for the partial words "j" or "jo".
    expect(queries).not.toContain('j');
    expect(queries).not.toContain('jo');
  });
});
