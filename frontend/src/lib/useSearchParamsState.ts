import { useCallback } from 'react';
import { useSearchParams } from 'react-router';

export type ParamPatch = Record<string, string | number | boolean | null | undefined>;

/**
 * Page state (filters, sort, page) lives in the URL so every view is linkable and the back
 * button works. Returns the current params and an `update` that merges a patch: null, undefined
 * or empty-string values remove the key. Any change other than `page` itself resets paging.
 */
export function useSearchParamsState() {
  const [params, setParams] = useSearchParams();

  const update = useCallback(
    (patch: ParamPatch, options: { replace?: boolean } = {}) => {
      setParams(
        (current) => {
          const next = new URLSearchParams(current);
          for (const [key, value] of Object.entries(patch)) {
            if (value === null || value === undefined || value === '') {
              next.delete(key);
            } else {
              next.set(key, String(value));
            }
          }
          if (!('page' in patch)) {
            next.delete('page');
          }
          return next;
        },
        { replace: options.replace ?? false },
      );
    },
    [setParams],
  );

  return [params, update] as const;
}

/** Reads a non-negative integer param, falling back to `fallback` when missing or malformed. */
export function intParam(params: URLSearchParams, key: string, fallback: number): number {
  const raw = params.get(key);
  const value = raw === null ? NaN : Number(raw);
  return Number.isInteger(value) && value >= 0 ? value : fallback;
}
