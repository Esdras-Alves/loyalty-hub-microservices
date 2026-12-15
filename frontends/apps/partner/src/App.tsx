import {
  createApiClient,
  ErrorNotice,
  formatMoney,
  formatPoints,
  Loading,
  Panel,
  type ApiClient,
  type PartnerRule,
  type Purchase,
  type RemoteAppProps,
} from '@loyalty/shared';
import { useEffect, useMemo, useState } from 'react';
import styles from './App.module.css';
import { PurchaseForm } from './PurchaseForm';

/** "Portal do Parceiro": regra de acúmulo e registro de compras. */
export default function App({ session, apiUrl }: RemoteAppProps) {
  const api = useMemo(() => createApiClient(apiUrl, session), [apiUrl, session]);
  const { rule, error, reload } = usePartnerRule(api);
  const [purchases, setPurchases] = useState<Purchase[]>([]);

  if (!rule) {
    return error ? (
      <ErrorNotice error={error} onRetry={reload} />
    ) : (
      <Loading label="Buscando sua regra de pontos" />
    );
  }

  // Reenviar a mesma compra devolve o registro original: não vira uma linha nova.
  const addPurchase = (purchase: Purchase) =>
    setPurchases((current) => [purchase, ...current.filter(({ id }) => id !== purchase.id)]);

  return (
    <div className="lh-stack">
      <div>
        <h1>{rule.name}</h1>
        <p>{describeRule(rule)}</p>
      </div>
      {!rule.active && (
        <div className="lh-notice lh-notice--wait" role="status">
          <p>Sua parceria está pausada. Novas compras não geram pontos.</p>
        </div>
      )}
      <div className={styles.columns}>
        <Panel title="Registrar compra">
          <PurchaseForm api={api} rule={rule} onRegistered={addPurchase} />
        </Panel>
        <Panel title="Registradas nesta sessão">
          {purchases.length === 0 ? (
            <p className="lh-muted">As compras que você registrar aparecem aqui.</p>
          ) : (
            <ul className={styles.list}>
              {purchases.map((purchase) => (
                <li key={purchase.id}>
                  <div>
                    <p className={styles.order}>{purchase.externalId}</p>
                    <p className="lh-muted">
                      {purchase.customerId}, {formatMoney(purchase.amount, purchase.currency)}
                    </p>
                  </div>
                  <p className={styles.points}>+{formatPoints(purchase.points)} pontos</p>
                </li>
              ))}
            </ul>
          )}
        </Panel>
      </div>
    </div>
  );
}

function describeRule(rule: PartnerRule): string {
  const unit = rule.pointsPerCurrencyUnit === 1 ? 'ponto' : 'pontos';
  const rate = `Cada real gasto rende ${formatPoints(rule.pointsPerCurrencyUnit)} ${unit} ao cliente`;
  return rule.minimumAmount > 0
    ? `${rate}, em compras a partir de ${formatMoney(rule.minimumAmount)}.`
    : `${rate}.`;
}

function usePartnerRule(api: ApiClient) {
  const [rule, setRule] = useState<PartnerRule | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    api.get<PartnerRule>('/bff/partner/rule').then(
      (loaded) => {
        if (active) {
          setRule(loaded);
        }
      },
      (failure: unknown) => {
        if (active) {
          setError(failure);
        }
      },
    );
    return () => {
      active = false;
    };
  }, [api, attempt]);

  const reload = () => {
    setError(null);
    setAttempt((current) => current + 1);
  };
  return { rule, error, reload };
}
