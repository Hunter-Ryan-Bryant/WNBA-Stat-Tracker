import { QueryClient } from '@tanstack/react-query';
import { ApiError } from './client';

/**
 * Retry policy: the hosted API sleeps when idle and takes about 15 seconds to wake up, during which
 * requests fail or time out. Keep retrying those (network errors and 5xx) with backoff for roughly
 * three minutes, a wide margin, but never retry a 4xx: it won't change.
 */
export function shouldRetry(failureCount: number, error: unknown): boolean {
  if (error instanceof ApiError && error.status < 500) {
    return false;
  }
  return failureCount < 12;
}

export function retryDelay(attempt: number): number {
  return Math.min(1000 * 2 ** attempt, 20_000);
}

export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        // Data only changes when a new import is deployed.
        staleTime: 5 * 60_000,
        refetchOnWindowFocus: false,
        retry: shouldRetry,
        retryDelay,
      },
    },
  });
}
