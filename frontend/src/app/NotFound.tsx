import { Link } from 'react-router';
import { useDocumentTitle } from '../lib/useDocumentTitle';

export function NotFound({ what = 'page' }: { what?: string }) {
  useDocumentTitle('Not found');
  return (
    <div className="py-16 text-center">
      <p className="text-sm font-medium text-accent">404</p>
      <h1 className="mt-2 text-2xl font-bold">We couldn't find that {what}</h1>
      <p className="mt-2 text-muted">It may have moved, or the link may be mistyped.</p>
      <Link
        to="/"
        className="mt-6 inline-block rounded-md bg-accent px-4 py-2 text-sm font-medium text-surface"
      >
        Back to home
      </Link>
    </div>
  );
}
