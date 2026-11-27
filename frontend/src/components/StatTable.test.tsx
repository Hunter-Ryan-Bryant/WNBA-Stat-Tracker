import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { StatValues } from '../api/types';
import { fakeballFields } from '../test/fixtures';
import { StatTable, type LeadingColumn } from './StatTable';
import { describe, expect, it, vi } from 'vitest';

interface Row {
  name: string;
  stats: StatValues;
}

const rows: Row[] = [
  { name: 'Alex Keeper', stats: { appearances: 30, goals: 1200, accuracy: 0.5123 } },
  { name: 'Sam Striker', stats: { appearances: 28, goals: 15, accuracy: null } },
];
const leading: LeadingColumn<Row>[] = [{ id: 'name', header: 'Player', cell: (row) => row.name }];

function renderTable(sort?: { key: string; desc: boolean; onChange: (key: string, desc: boolean) => void }) {
  render(
    <StatTable
      caption="Fakeball stats"
      rows={rows}
      getRowId={(row) => row.name}
      leading={leading}
      fields={fakeballFields.fields}
      sort={sort}
    />,
  );
  return screen.getByRole('table', { name: 'Fakeball stats' });
}

describe('StatTable', () => {
  it('renders any sport from field metadata alone', () => {
    const table = renderTable();

    const headers = within(table)
      .getAllByRole('columnheader')
      .map((th) => th.textContent);
    expect(headers).toEqual(['Player', 'APP', 'GLS', 'ACC']);

    const [, first, second] = within(table).getAllByRole('row') as [HTMLElement, HTMLElement, HTMLElement];
    expect(
      within(first)
        .getAllByRole('cell')
        .map((td) => td.textContent),
    ).toEqual(['Alex Keeper', '30', '1,200', '51.2']);
    expect(within(second).getAllByRole('cell').at(-1)).toHaveTextContent('—');
  });

  it('marks the sorted column and reports clicks: a new column sorts descending first', async () => {
    const onChange = vi.fn();
    const table = renderTable({ key: 'goals', desc: true, onChange });

    expect(within(table).getByRole('columnheader', { name: /GLS/ })).toHaveAttribute(
      'aria-sort',
      'descending',
    );
    expect(within(table).getByRole('columnheader', { name: /APP/ })).not.toHaveAttribute('aria-sort');

    await userEvent.click(within(table).getByRole('button', { name: /APP/ }));
    expect(onChange).toHaveBeenLastCalledWith('appearances', true);

    await userEvent.click(within(table).getByRole('button', { name: /GLS/ }));
    expect(onChange).toHaveBeenLastCalledWith('goals', false);
  });

  it('has no sort buttons when the caller does not sort', () => {
    const table = renderTable();
    expect(within(table).queryAllByRole('button')).toHaveLength(0);
  });
});
