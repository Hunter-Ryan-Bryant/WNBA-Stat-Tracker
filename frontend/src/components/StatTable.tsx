import { createColumnHelper, rowSortingFeature, tableFeatures, useTable } from '@tanstack/react-table';
import type { SortingState, Updater } from '@tanstack/react-table';
import { useMemo, type ReactNode } from 'react';
import type { StatField, StatValues } from '../api/types';
import { formatStat } from '../lib/format';

const features = tableFeatures({ rowSortingFeature });
const noSorting: SortingState = [];

/** A non-stat column (rank, player, team…), rendered by the caller. */
export interface LeadingColumn<T> {
  id: string;
  header: string;
  cell: (row: T) => ReactNode;
  /** Keep this column visible while the stats scroll horizontally. */
  sticky?: boolean;
  align?: 'left' | 'right';
  /** Drop this column on narrow screens so the stats stay in view. */
  hideOnMobile?: boolean;
}

export interface SortControl {
  key: string;
  desc: boolean;
  onChange: (key: string, desc: boolean) => void;
}

interface StatTableProps<T extends { stats: StatValues }> {
  caption: string;
  rows: T[];
  getRowId: (row: T, index: number) => string;
  leading: LeadingColumn<T>[];
  /** Stat columns, straight from the API's field metadata. */
  fields: StatField[];
  /** Server-side sorting. Omit for a static table. */
  sort?: SortControl;
  rowClassName?: (row: T) => string | undefined;
  /** Zebra-stripe rows (off when rows are grouped, e.g. seasons with their stints). */
  striped?: boolean;
}

/**
 * A stat table driven entirely by field metadata: columns, labels and number formats come from
 * `/stats/fields`, so it renders any sport. Sorting is delegated to the server (the API sorts in
 * SQL, so pagination stays correct); the table only reports which column was clicked.
 */
export function StatTable<T extends { stats: StatValues }>({
  caption,
  rows,
  getRowId,
  leading,
  fields,
  sort,
  rowClassName,
  striped = true,
}: StatTableProps<T>) {
  const columns = useMemo(() => {
    const helper = createColumnHelper<typeof features, T>();
    return helper.columns([
      ...leading.map((column) =>
        helper.display({
          id: column.id,
          header: column.header,
          cell: (info) => column.cell(info.row.original),
          enableSorting: false,
        }),
      ),
      ...fields.map((field) =>
        helper.accessor((row) => row.stats[field.key] ?? null, {
          id: field.key,
          header: field.abbreviation,
          cell: (info) => formatStat(info.getValue(), field.kind),
          enableSorting: field.sortable,
        }),
      ),
    ]);
  }, [leading, fields]);

  const sorting = useMemo<SortingState>(
    () => (sort ? [{ id: sort.key, desc: sort.desc }] : noSorting),
    [sort],
  );

  const onSortingChange = (updater: Updater<SortingState>) => {
    const next = typeof updater === 'function' ? updater(sorting) : updater;
    const first = next[0];
    if (sort && first) {
      sort.onChange(first.id, first.desc);
    }
  };

  const table = useTable({
    features,
    columns,
    data: rows,
    getRowId: (row, index) => getRowId(row, index),
    state: { sorting },
    onSortingChange,
    manualSorting: true,
    enableSorting: sort !== undefined,
    enableMultiSort: false,
    enableSortingRemoval: false,
    sortDescFirst: true,
  });

  const fieldsByKey = new Map(fields.map((field) => [field.key, field]));
  const leadingById = new Map(leading.map((column) => [column.id, column]));

  const cellClass = (columnId: string) => {
    const lead = leadingById.get(columnId);
    if (lead) {
      return [
        'px-2 py-2 whitespace-nowrap sm:px-3',
        lead.align === 'right' ? 'text-right tabular-nums' : 'text-left',
        lead.sticky ? 'sticky left-0 z-10 bg-inherit' : '',
        lead.hideOnMobile ? 'hidden sm:table-cell' : '',
      ].join(' ');
    }
    const sorted = sort?.key === columnId;
    return `px-2 py-2 text-right tabular-nums whitespace-nowrap sm:px-3 ${sorted ? 'font-semibold text-ink' : ''}`;
  };

  return (
    <div className="overflow-x-auto rounded-lg border border-line bg-card">
      <table className="w-full border-collapse text-sm">
        <caption className="sr-only">{caption}</caption>
        <thead className="border-b border-line text-xs tracking-wide text-muted uppercase">
          {table.getHeaderGroups().map((group) => (
            <tr key={group.id} className="bg-card">
              {group.headers.map((header) => {
                const field = fieldsByKey.get(header.column.id);
                const sorted = header.column.getIsSorted();
                const canSort = header.column.getCanSort();
                const label = <table.FlexRender header={header} />;
                return (
                  <th
                    key={header.id}
                    scope="col"
                    aria-sort={sorted ? (sorted === 'desc' ? 'descending' : 'ascending') : undefined}
                    className={`${cellClass(header.column.id)} font-medium`}
                  >
                    {canSort ? (
                      <button
                        type="button"
                        onClick={header.column.getToggleSortingHandler()}
                        title={field ? `Sort by ${field.label}` : undefined}
                        className={`inline-flex items-center gap-1 uppercase hover:text-ink ${sorted ? 'text-accent' : ''}`}
                      >
                        {label}
                        <span aria-hidden="true" className="w-2">
                          {sorted === 'desc' ? '▼' : sorted === 'asc' ? '▲' : ''}
                        </span>
                      </button>
                    ) : field ? (
                      <abbr title={field.label} className="no-underline">
                        {label}
                      </abbr>
                    ) : (
                      label
                    )}
                  </th>
                );
              })}
            </tr>
          ))}
        </thead>
        <tbody>
          {table.getRowModel().rows.map((row) => (
            <tr
              key={row.id}
              className={`border-b border-line bg-card last:border-0 ${striped ? 'even:bg-row-alt' : ''} ${rowClassName?.(row.original) ?? ''}`}
            >
              {row.getAllCells().map((cell) => (
                <td key={cell.id} className={cellClass(cell.column.id)}>
                  <table.FlexRender cell={cell} />
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
