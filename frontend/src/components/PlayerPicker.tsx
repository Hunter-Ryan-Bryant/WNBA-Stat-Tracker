import { useQuery } from '@tanstack/react-query';
import { useEffect, useId, useRef, useState, type KeyboardEvent } from 'react';
import { queries } from '../api/queries';

const DEBOUNCE_MS = 200;
const RESULTS = 8;

/**
 * Type-ahead player search following the ARIA combobox pattern: arrow keys move through the
 * suggestions, Enter picks one, Escape closes the list. Only players from `league` are offered,
 * minus those already chosen.
 */
export function PlayerPicker({
  league,
  exclude,
  disabled,
  onPick,
}: {
  league: string;
  exclude: string[];
  disabled?: boolean;
  onPick: (slug: string) => void;
}) {
  const inputId = useId();
  const listId = useId();
  const [text, setText] = useState('');
  const [query, setQuery] = useState('');
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(0);
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined);
  useEffect(() => () => clearTimeout(timer.current), []);

  const search = useQuery({
    ...queries.playerSearch({ q: query, league, size: RESULTS + exclude.length }),
    enabled: query.length > 0,
  });
  const options = (search.data?.content ?? []).filter((p) => !exclude.includes(p.slug)).slice(0, RESULTS);
  const expanded = open && query.length > 0 && !disabled;

  const onChange = (value: string) => {
    setText(value);
    setOpen(true);
    setActive(0);
    clearTimeout(timer.current);
    timer.current = setTimeout(() => setQuery(value.trim()), DEBOUNCE_MS);
  };

  const pick = (slug: string) => {
    onPick(slug);
    clearTimeout(timer.current);
    setText('');
    setQuery('');
    setOpen(false);
  };

  const onKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'ArrowDown' && options.length > 0) {
      event.preventDefault();
      setOpen(true);
      setActive((i) => (i + 1) % options.length);
    } else if (event.key === 'ArrowUp' && options.length > 0) {
      event.preventDefault();
      setActive((i) => (i - 1 + options.length) % options.length);
    } else if (event.key === 'Enter' && expanded) {
      const option = options[active];
      if (option) {
        event.preventDefault();
        pick(option.slug);
      }
    } else if (event.key === 'Escape') {
      setOpen(false);
    }
  };

  return (
    <div className="relative flex min-w-64 flex-1 flex-col gap-1 sm:max-w-sm">
      <label htmlFor={inputId} className="text-xs font-medium text-muted">
        Add a player
      </label>
      <input
        id={inputId}
        type="text"
        role="combobox"
        aria-expanded={expanded}
        aria-controls={listId}
        aria-autocomplete="list"
        aria-activedescendant={expanded && options[active] ? `${listId}-${options[active].slug}` : undefined}
        autoComplete="off"
        value={text}
        disabled={disabled}
        placeholder={disabled ? 'Up to four players' : 'Search by name'}
        onChange={(event) => onChange(event.target.value)}
        onKeyDown={onKeyDown}
        onFocus={() => setOpen(true)}
        onBlur={() => setOpen(false)}
        className="rounded-md border border-line bg-card px-3 py-1.5 text-sm disabled:opacity-50"
      />
      <ul
        id={listId}
        role="listbox"
        aria-label="Matching players"
        hidden={!expanded}
        className="absolute top-full z-20 mt-1 w-full overflow-hidden rounded-md border border-line bg-card shadow-lg"
      >
        {options.map((option, index) => (
          <li
            key={option.slug}
            id={`${listId}-${option.slug}`}
            role="option"
            aria-selected={index === active}
            // mousedown, not click: it fires before the input's blur closes the list.
            onMouseDown={(event) => {
              event.preventDefault();
              pick(option.slug);
            }}
            onMouseEnter={() => setActive(index)}
            className={`cursor-pointer px-3 py-2 text-sm ${index === active ? 'bg-accent-soft text-accent' : ''}`}
          >
            {option.displayName}
          </li>
        ))}
        {expanded && !search.isPending && options.length === 0 && (
          <li className="px-3 py-2 text-sm text-muted">No matching players in this league</li>
        )}
      </ul>
    </div>
  );
}
