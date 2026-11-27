import { render, screen, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { field } from '../test/fixtures';
import { TrendChart } from './TrendChart';

const ppg = field('ppg', 'PPG', 'PER_GAME', 'Points per game');

describe('TrendChart', () => {
  it('needs no legend for a single series', () => {
    render(<TrendChart field={ppg} series={[{ id: 'a', label: 'Alex', points: [] }]} />);
    expect(screen.queryByRole('list', { name: 'Legend' })).not.toBeInTheDocument();
    expect(screen.getByRole('img', { name: 'Points per game by season' })).toBeInTheDocument();
  });

  it('names every series in a legend when there are several', () => {
    render(
      <TrendChart
        field={ppg}
        series={[
          { id: 'a', label: 'Alex Keeper', points: [{ season: '2024', stats: { ppg: 10 } }] },
          { id: 'b', label: 'Sam Striker', points: [{ season: '2024', stats: { ppg: 12 } }] },
        ]}
      />,
    );
    const legend = screen.getByRole('list', { name: 'Legend' });
    expect(
      within(legend)
        .getAllByRole('listitem')
        .map((item) => item.textContent),
    ).toEqual(['Alex Keeper', 'Sam Striker']);
    expect(screen.getByRole('img', { name: /for Alex Keeper, Sam Striker/ })).toBeInTheDocument();
  });
});
