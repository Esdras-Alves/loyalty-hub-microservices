import { EmptyState, ErrorNotice, Loading } from '@loyalty/shared';
import { Link } from 'react-router';
import { useRedemptions } from './queries';
import { RedemptionList } from './RedemptionList';

export function RedemptionsPage({ basePath }: { basePath: string }) {
  const { data, error, refetch } = useRedemptions();

  if (!data) {
    return error ? (
      <ErrorNotice error={error} onRetry={() => void refetch()} />
    ) : (
      <Loading label="Buscando seus resgates" />
    );
  }
  return (
    <div className="lh-stack">
      <h1>Resgates</h1>
      <div className="lh-panel">
        {data.content.length === 0 ? (
          <EmptyState title="Você ainda não fez resgates">
            <Link to={`${basePath}/recompensas`}>Ver recompensas</Link>
          </EmptyState>
        ) : (
          <RedemptionList redemptions={data.content} />
        )}
      </div>
    </div>
  );
}
