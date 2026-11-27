interface PaginationProps {
  page: number;
  totalPages: number;
  totalElements: number;
  noun: string;
  onChange: (page: number) => void;
}

/** Previous/next paging for server-paginated lists. `page` is zero-based, as in the API. */
export function Pagination({ page, totalPages, totalElements, noun, onChange }: PaginationProps) {
  if (totalPages <= 1) {
    return (
      <p className="text-sm text-muted">
        {totalElements} {totalElements === 1 ? noun : `${noun}s`}
      </p>
    );
  }
  const button =
    'rounded-md border border-line px-3 py-1.5 text-sm enabled:hover:bg-row-alt disabled:opacity-40';
  return (
    <nav aria-label="Pagination" className="flex items-center justify-between gap-4 text-sm">
      <p className="text-muted">
        Page {page + 1} of {totalPages} · {totalElements} {noun}s
      </p>
      <div className="flex gap-2">
        <button type="button" className={button} disabled={page === 0} onClick={() => onChange(page - 1)}>
          Previous
        </button>
        <button
          type="button"
          className={button}
          disabled={page >= totalPages - 1}
          onClick={() => onChange(page + 1)}
        >
          Next
        </button>
      </div>
    </nav>
  );
}
