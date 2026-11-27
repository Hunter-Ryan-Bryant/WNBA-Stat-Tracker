import { ApiError } from './client';
import { retryDelay, shouldRetry } from './queryClient';
import { describe, expect, it } from 'vitest';

describe('retry policy', () => {
  it('never retries client errors: a 404 or 400 will not change', () => {
    expect(shouldRetry(0, new ApiError(404, undefined))).toBe(false);
    expect(shouldRetry(0, new ApiError(400, undefined))).toBe(false);
  });

  it('keeps retrying network failures and 5xx while the API wakes up, then gives up', () => {
    expect(shouldRetry(0, new TypeError('Failed to fetch'))).toBe(true);
    expect(shouldRetry(5, new ApiError(503, undefined))).toBe(true);
    expect(shouldRetry(12, new ApiError(503, undefined))).toBe(false);
  });

  it('backs off exponentially up to 20 seconds', () => {
    expect(retryDelay(0)).toBe(1000);
    expect(retryDelay(3)).toBe(8000);
    expect(retryDelay(10)).toBe(20_000);
  });
});
