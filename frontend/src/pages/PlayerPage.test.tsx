import { screen, within } from '@testing-library/react';
import { renderApp } from '../test/renderApp';
import { describe, expect, it } from 'vitest';

describe('PlayerPage', () => {
  it('shows the bio, each season, a traded season’s stints, and the labelled career line', async () => {
    renderApp('/players/jordan-abernathy');

    expect(await screen.findByRole('heading', { level: 1, name: 'Jordan Abernathy' })).toBeInTheDocument();
    expect(screen.getByText('5′11″')).toBeInTheDocument();
    expect(screen.getByText('Northern Plains')).toBeInTheDocument();
    // Country is unknown, so it is left out rather than shown blank.
    expect(screen.queryByText('Country')).not.toBeInTheDocument();

    const table = await screen.findByRole('table', { name: /Jordan Abernathy's WNBA seasons/ });
    const rows = within(table)
      .getAllByRole('row')
      .slice(1)
      .map((row) =>
        within(row)
          .getAllByRole('cell')
          .slice(0, 2)
          .map((cell) => cell.textContent),
      );
    expect(rows).toEqual([
      ['2023', 'HBR'],
      ['2024', '2 teams'],
      ['', 'HBR'],
      ['', 'MVS'],
      ['2025', 'MVS'],
      ['Career (2023–2025)', '3 seasons'],
    ]);
    expect(screen.getByText(/career totals cover 2023–2025 only/i)).toBeInTheDocument();
  });

  it('charts the sport’s headline stat over time', async () => {
    renderApp('/players/jordan-abernathy');
    expect(await screen.findByRole('heading', { name: 'Points per game by season' })).toBeInTheDocument();
    expect(screen.getByRole('img', { name: 'Points per game by season' })).toBeInTheDocument();
  });

  it('shows a not-found page for an unknown player', async () => {
    renderApp('/players/nobody');
    expect(await screen.findByRole('heading', { name: /couldn't find that player/i })).toBeInTheDocument();
  });
});
