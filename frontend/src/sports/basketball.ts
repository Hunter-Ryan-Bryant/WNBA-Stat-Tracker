import type { SportPresentation } from './index';

export const basketball: SportPresentation = {
  statViews: [
    {
      id: 'per-game',
      label: 'Per game',
      keys: [
        'games',
        'games_started',
        'mpg',
        'ppg',
        'rpg',
        'apg',
        'spg',
        'bpg',
        'topg',
        'fg_pct',
        'fg3_pct',
        'ft_pct',
        'ts_pct',
      ],
    },
    {
      id: 'totals',
      label: 'Totals',
      keys: [
        'games',
        'games_started',
        'minutes',
        'points',
        'rebounds',
        'oreb',
        'dreb',
        'assists',
        'steals',
        'blocks',
        'turnovers',
        'fouls',
      ],
    },
    {
      id: 'shooting',
      label: 'Shooting',
      keys: ['fgm', 'fga', 'fg_pct', 'fg3m', 'fg3a', 'fg3_pct', 'ftm', 'fta', 'ft_pct', 'efg_pct', 'ts_pct'],
    },
  ],
};
