import { QueryClient, QueryClientProvider, useQuery } from '@tanstack/react-query';
import { act, render, screen } from '@testing-library/react';
import { ApiWakeBanner, SLOW_REQUEST_MS } from './ApiWakeBanner';
import { expect, it, vi } from 'vitest';

function NeverLoads() {
  useQuery({ queryKey: ['slow'], queryFn: () => new Promise(() => {}) });
  return null;
}

it('explains the wait only once a request has been slow for a while', async () => {
  vi.useFakeTimers();
  try {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <ApiWakeBanner />
        <NeverLoads />
      </QueryClientProvider>,
    );
    // Let the query start; the notice's clock starts once React has rendered it.
    await act(() => vi.advanceTimersByTimeAsync(0));
    await act(() => vi.advanceTimersByTimeAsync(SLOW_REQUEST_MS - 100));
    expect(screen.queryByText(/waking up/i)).not.toBeInTheDocument();

    await act(() => vi.advanceTimersByTimeAsync(200));
    expect(screen.getByText(/waking up the stats api/i)).toBeInTheDocument();
  } finally {
    vi.useRealTimers();
  }
});
