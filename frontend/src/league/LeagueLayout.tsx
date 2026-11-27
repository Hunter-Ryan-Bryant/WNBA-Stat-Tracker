import { useQuery } from '@tanstack/react-query';
import { Outlet, useParams } from 'react-router';
import { queries } from '../api/queries';
import { ErrorMessage, Loading } from '../components/states';
import { NotFound } from '../app/NotFound';
import { LeagueContext } from './LeagueContext';

/**
 * Resolves the `:league` route segment to a league and its sport metadata, which every league
 * page needs to render (stat fields drive tables, charts and filters).
 */
export function LeagueLayout() {
  const { league: code = '' } = useParams();
  const leagues = useQuery(queries.leagues());
  const league = leagues.data?.find((candidate) => candidate.code === code);
  const fields = useQuery({ ...queries.fields(code), enabled: league !== undefined });

  if (leagues.isPending) {
    return <Loading />;
  }
  if (leagues.isError) {
    return <ErrorMessage error={leagues.error} onRetry={() => void leagues.refetch()} />;
  }
  if (!league) {
    return <NotFound what="league" />;
  }
  if (fields.isPending) {
    return <Loading />;
  }
  if (fields.isError) {
    return <ErrorMessage error={fields.error} onRetry={() => void fields.refetch()} />;
  }
  return (
    <LeagueContext value={{ league, fields: fields.data }}>
      <Outlet />
    </LeagueContext>
  );
}
