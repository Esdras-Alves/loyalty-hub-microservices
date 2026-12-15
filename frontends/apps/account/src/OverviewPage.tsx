import {
  EmptyState,
  ErrorNotice,
  formatDate,
  formatDateTime,
  formatPoints,
  Loading,
  Panel,
  type Dashboard,
  type LedgerEntry,
} from '@loyalty/shared';
import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { ENTRY_LABELS } from './labels';
import lists from './lists.module.css';
import styles from './OverviewPage.module.css';
import { useDashboard } from './queries';
import { RedemptionList } from './RedemptionList';

export function OverviewPage({ displayName, basePath }: { displayName: string; basePath: string }) {
  const { data, error, refetch } = useDashboard();
  const retry = () => void refetch();

  if (!data) {
    return error ? (
      <ErrorNotice error={error} onRetry={retry} />
    ) : (
      <Loading label="Buscando seu saldo" />
    );
  }

  return (
    <div className="lh-stack">
      <h1>Olá, {displayName}</h1>
      {data.balance ? (
        <BalanceTicket balance={data.balance} basePath={basePath} />
      ) : (
        <Unavailable onRetry={retry}>
          Seu saldo está indisponível agora. Seus pontos continuam guardados.
        </Unavailable>
      )}
      <div className={styles.columns}>
        <Section
          title="Extrato"
          items={data.recentActivity}
          onRetry={retry}
          empty={
            <EmptyState title="Seu extrato está vazio">
              <p>Os pontos aparecem aqui depois da primeira compra em um parceiro.</p>
            </EmptyState>
          }
        >
          {(entries) => <ActivityList entries={entries} />}
        </Section>
        <div className="lh-stack">
          <Section
            title="Últimos resgates"
            items={data.recentRedemptions}
            onRetry={retry}
            empty={
              <EmptyState title="Você ainda não fez resgates">
                <Link to={`${basePath}/recompensas`}>Ver recompensas</Link>
              </EmptyState>
            }
          >
            {(redemptions) => <RedemptionList redemptions={redemptions} />}
          </Section>
          <Section
            title="Avisos"
            items={data.notifications}
            onRetry={retry}
            empty={<EmptyState title="Nenhum aviso por enquanto" />}
          >
            {(notifications) => (
              <ul className={lists.list}>
                {notifications.map((notification) => (
                  <li key={notification.id}>
                    <div>
                      <p className={lists.title}>{notification.title}</p>
                      <p>{notification.message}</p>
                      <p className="lh-muted">{formatDateTime(notification.createdAt)}</p>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </Section>
        </div>
      </div>
    </div>
  );
}

function BalanceTicket({
  balance,
  basePath,
}: {
  balance: NonNullable<Dashboard['balance']>;
  basePath: string;
}) {
  return (
    <section className={styles.ticket} aria-label="Saldo de pontos">
      <div className={styles.balance}>
        <p>Você tem</p>
        <p className={styles.points}>
          <strong>{formatPoints(balance.points)}</strong> pontos
        </p>
        <Link to={`${basePath}/recompensas`} className={styles.cta}>
          Trocar por recompensas
        </Link>
      </div>
      <div className={styles.stub}>
        <p>Próximo vencimento</p>
        <p className={styles.date}>
          {balance.nextExpiration ? formatDate(balance.nextExpiration) : 'Nenhum'}
        </p>
        <p>
          {balance.expiringIn30Days > 0
            ? `${formatPoints(balance.expiringIn30Days)} pontos vencem em 30 dias`
            : 'Nada vence nos próximos 30 dias'}
        </p>
      </div>
    </section>
  );
}

function Unavailable({ children, onRetry }: { children: ReactNode; onRetry: () => void }) {
  return (
    <div className="lh-notice lh-notice--wait" role="status">
      <p>{children}</p>
      <button type="button" className="lh-button lh-button--quiet" onClick={onRetry}>
        Tentar de novo
      </button>
    </div>
  );
}

/** O BFF devolve null quando o serviço falhou: é diferente de uma lista vazia. */
function Section<T>({
  title,
  items,
  empty,
  onRetry,
  children,
}: {
  title: string;
  items: T[] | null;
  empty: ReactNode;
  onRetry: () => void;
  children: (items: T[]) => ReactNode;
}) {
  if (items === null) {
    return (
      <Panel title={title}>
        <Unavailable onRetry={onRetry}>Não conseguimos carregar esta parte agora.</Unavailable>
      </Panel>
    );
  }
  return <Panel title={title}>{items.length === 0 ? empty : children(items)}</Panel>;
}

function ActivityList({ entries }: { entries: LedgerEntry[] }) {
  return (
    <ul className={lists.list}>
      {entries.map((entry) => (
        <li key={entry.id}>
          <div>
            <p className={lists.title}>{ENTRY_LABELS[entry.type]}</p>
            <p className="lh-muted">{formatDateTime(entry.createdAt)}</p>
            {entry.type === 'CREDIT' && entry.expiresAt && entry.remainingPoints > 0 && (
              <p className="lh-muted">
                {formatPoints(entry.remainingPoints)} disponíveis até {formatDate(entry.expiresAt)}
              </p>
            )}
          </div>
          <p className={lists.amount} data-type={entry.type}>
            {entry.type === 'CREDIT' ? '+' : '−'}
            {formatPoints(entry.points)}
          </p>
        </li>
      ))}
    </ul>
  );
}
