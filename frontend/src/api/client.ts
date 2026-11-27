import createClient from 'openapi-fetch';
import type { paths } from './schema';

/**
 * Where the API lives. Production builds set VITE_API_BASE_URL (the API is hosted separately);
 * in development it is unset and requests go to this origin, where Vite proxies /api.
 */
export const API_BASE_URL =
  (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/+$/, '') || window.location.origin;

/** Typed client generated from api/openapi.json (`npm run gen:api`). */
export const api = createClient<paths>({
  baseUrl: API_BASE_URL,
  // Look fetch up on every call rather than capturing it once, so test doubles (MSW) apply.
  fetch: (request) => globalThis.fetch(request),
});

/** An RFC 9457 problem detail, as the API returns for every error. */
export interface Problem {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  errors?: { parameter: string; message: string }[];
  /** On a 404: what kind of thing was missing ("player") and which ("a, b"). */
  resource?: string;
  key?: string;
}

/** A non-2xx response. Network failures stay as the browser's TypeError. */
export class ApiError extends Error {
  readonly status: number;
  readonly problem: Problem | undefined;

  constructor(status: number, problem: Problem | undefined) {
    super(problem?.detail ?? `Request failed with status ${status}`);
    this.name = 'ApiError';
    this.status = status;
    this.problem = problem;
  }
}

export function isNotFound(error: unknown): boolean {
  return error instanceof ApiError && error.status === 404;
}

/** Resolves an openapi-fetch call to its data, or throws an {@link ApiError}. */
export async function unwrap<T>(
  call: Promise<{ data?: T; error?: unknown; response: Response }>,
): Promise<T> {
  const { data, error, response } = await call;
  if (!response.ok || data === undefined) {
    throw new ApiError(response.status, (error ?? undefined) as Problem | undefined);
  }
  return data;
}
