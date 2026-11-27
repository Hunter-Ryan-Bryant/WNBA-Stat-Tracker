import { useQuery } from '@tanstack/react-query';
import { Navigate } from 'react-router';
import { queries } from '../api/queries';
import { EmptyState, ErrorMessage, Loading } from '../components/states';

/** `/` → the API's default league, e.g. `/wnba`. */
export function DefaultLeagueRedirect() {
  const leagues = useQuery(queries.leagues());
  if (leagues.isPending) {
    return <Loading />;
  }
  if (leagues.isError) {
    return <ErrorMessage error={leagues.error} onRetry={() => void leagues.refetch()} />;
  }
  const target = leagues.data.find((league) => league.defaultLeague) ?? leagues.data[0];
  if (!target) {
    return <EmptyState title="No leagues yet">The API has no data loaded.</EmptyState>;
  }
  return <Navigate to={`/${target.code}`} replace />;
}
