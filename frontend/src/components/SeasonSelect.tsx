import { useQuery } from '@tanstack/react-query';
import { queries } from '../api/queries';
import { SelectField } from './controls';

export const CAREER = 'career';
const LATEST = '';

/**
 * A league's seasons, newest first. "Latest" is the empty value, so the URL stays clean and the
 * API picks the newest season itself; `includeCareer` adds a "Career" option.
 */
export function SeasonSelect({
  league,
  value,
  onChange,
  includeCareer = false,
  disabled,
}: {
  league: string;
  value: string | undefined;
  onChange: (season: string | null) => void;
  includeCareer?: boolean;
  disabled?: boolean;
}) {
  const seasons = useQuery(queries.seasons(league));
  return (
    <SelectField
      label="Season"
      width="w-28"
      value={value ?? LATEST}
      disabled={disabled}
      options={[
        { value: LATEST, label: 'Latest' },
        ...(includeCareer ? [{ value: CAREER, label: 'Career' }] : []),
        ...(seasons.data ?? []).map((season) => ({ value: season.label, label: season.label })),
      ]}
      onChange={(next) => onChange(next === LATEST ? null : next)}
    />
  );
}
