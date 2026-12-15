import { createApiClient, EmptyState, type RemoteAppProps } from '@loyalty/shared';
import { QueryClientProvider } from '@tanstack/react-query';
import { useMemo, useState } from 'react';
import { Link, NavLink, Route, Routes } from 'react-router';
import styles from './App.module.css';
import { CatalogPage } from './CatalogPage';
import { OverviewPage } from './OverviewPage';
import { ApiContext, createQueryClient } from './queries';
import { RedemptionsPage } from './RedemptionsPage';

/** "Minha Conta": saldo, extrato, recompensas e resgates do cliente. */
export default function App({ session, apiUrl, basePath }: RemoteAppProps) {
  const api = useMemo(() => createApiClient(apiUrl, session), [apiUrl, session]);
  const [queryClient] = useState(createQueryClient);
  const home = basePath || '/';

  return (
    <ApiContext value={api}>
      <QueryClientProvider client={queryClient}>
        <div className="lh-stack">
          <nav aria-label="Minha Conta" className={styles.tabs}>
            <NavLink to={home} end>
              Visão geral
            </NavLink>
            <NavLink to={`${basePath}/recompensas`}>Recompensas</NavLink>
            <NavLink to={`${basePath}/resgates`}>Resgates</NavLink>
          </nav>
          <Routes>
            <Route
              index
              element={<OverviewPage displayName={session.displayName} basePath={basePath} />}
            />
            <Route path="recompensas" element={<CatalogPage basePath={basePath} />} />
            <Route path="resgates" element={<RedemptionsPage basePath={basePath} />} />
            <Route
              path="*"
              element={
                <EmptyState title="Esta página não existe">
                  <Link to={home}>Voltar para a visão geral</Link>
                </EmptyState>
              }
            />
          </Routes>
        </div>
      </QueryClientProvider>
    </ApiContext>
  );
}
