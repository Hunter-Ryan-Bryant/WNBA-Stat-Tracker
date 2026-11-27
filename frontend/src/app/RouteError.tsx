import { isRouteErrorResponse, Link, useRouteError } from 'react-router';
import { NotFound } from './NotFound';

/** Last-resort boundary for errors thrown while rendering a route. */
export function RouteError() {
  const error = useRouteError();
  if (isRouteErrorResponse(error) && error.status === 404) {
    return <NotFound />;
  }
  return (
    <div className="mx-auto max-w-xl px-4 py-16 text-center">
      <h1 className="text-2xl font-bold">Something broke</h1>
      <p className="mt-2 text-muted">An unexpected error stopped this page from rendering.</p>
      {import.meta.env.DEV && error instanceof Error && (
        <pre className="mt-4 overflow-auto rounded bg-row-alt p-3 text-left text-xs">{error.stack}</pre>
      )}
      <Link to="/" className="mt-6 inline-block underline">
        Back to home
      </Link>
    </div>
  );
}
