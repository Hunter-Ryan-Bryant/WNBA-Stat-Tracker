import { createContext, useContext } from 'react';
import type { League, StatFields } from '../api/types';

export interface LeagueContextValue {
  league: League;
  /** The league's sport metadata: stat fields, positions, standings columns. */
  fields: StatFields;
}

export const LeagueContext = createContext<LeagueContextValue | null>(null);

/** The league of the current `/:league/...` route. Only valid inside {@link LeagueLayout}. */
export function useLeague(): LeagueContextValue {
  const value = useContext(LeagueContext);
  if (!value) {
    throw new Error('useLeague() must be used inside a /:league route');
  }
  return value;
}
