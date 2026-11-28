import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { league } from '../test/fixtures';
import { renderApp } from '../test/renderApp';
import { API, server } from '../test/server';
import { describe, expect, it } from 'vitest';

describe('routing', () => {
  it('sends / to the default league', async () => {
    server.use(
      http.get(`${API}/leagues`, () =>
        HttpResponse.json([league({ code: 'other', defaultLeague: false }), league({ code: 'wnba' })]),
      ),
    );
    const { router } = renderApp('/');

    await waitFor(() => expect(router.state.location.pathname).toBe('/wnba'));
    expect(await screen.findByRole('heading', { level: 1, name: 'WNBA' })).toBeInTheDocument();
  });

  it('shows a not-found page for an unknown league', async () => {
    renderApp('/nope');
    expect(await screen.findByRole('heading', { name: /couldn't find that league/i })).toBeInTheDocument();
  });

  it('shows a not-found page for an unknown path', async () => {
    renderApp('/wnba/stats/extra/segments');
    expect(await screen.findByRole('heading', { name: /couldn't find that page/i })).toBeInTheDocument();
  });
});

describe('navigation', () => {
  it('links to every section of the active league', async () => {
    renderApp('/wnba');
    const nav = await screen.findByRole('navigation', { name: 'Main' });
    await within(nav).findByRole('link', { name: 'Stats' });
    expect(
      within(nav)
        .getAllByRole('link')
        .map((link) => [link.textContent, link.getAttribute('href')]),
    ).toEqual([
      ['Home', '/wnba'],
      ['Stats', '/wnba/stats'],
      ['Teams', '/wnba/teams'],
      ['Standings', '/wnba/standings'],
      ['Compare', '/wnba/compare'],
      ['Players', '/players'],
    ]);
  });
});

describe('footer', () => {
  it('credits the active league’s data source', async () => {
    renderApp('/wnba');
    const credit = await screen.findByRole('link', { name: 'Stats from Example Source (CC BY 4.0)' });
    expect(credit).toHaveAttribute('href', 'https://example.org/data');
  });
});

describe('league switcher', () => {
  it('is hidden while there is only one league', async () => {
    renderApp('/wnba');
    await screen.findByRole('heading', { level: 1, name: 'WNBA' });
    expect(screen.queryByRole('combobox', { name: /league/i })).not.toBeInTheDocument();
  });

  it('switches league and keeps the current section', async () => {
    server.use(
      http.get(`${API}/leagues`, () =>
        HttpResponse.json([league(), league({ code: 'testbb', name: 'Test League', defaultLeague: false })]),
      ),
    );
    const { router } = renderApp('/wnba/stats');
    const banner = screen.getByRole('banner');

    await userEvent.selectOptions(await within(banner).findByRole('combobox', { name: /league/i }), 'testbb');

    await waitFor(() => expect(router.state.location.pathname).toBe('/testbb/stats'));
  });
});
