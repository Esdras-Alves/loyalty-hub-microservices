import {
  EmptyState,
  ErrorNotice,
  formatPoints,
  Loading,
  type CatalogItem,
  type Redemption,
} from '@loyalty/shared';
import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router';
import styles from './CatalogPage.module.css';
import { rejectionLabel } from './labels';
import { useCatalog, useRedeem } from './queries';

export function CatalogPage({ basePath }: { basePath: string }) {
  const catalog = useCatalog();
  const { redeem, reset, isRequesting, error, redemption } = useRedeem();
  const [selected, setSelected] = useState<CatalogItem | null>(null);

  if (!catalog.data) {
    return catalog.error ? (
      <ErrorNotice error={catalog.error} onRetry={() => void catalog.refetch()} />
    ) : (
      <Loading label="Buscando recompensas" />
    );
  }
  const { balance, items } = catalog.data;
  const busy = isRequesting || redemption?.status === 'PENDING';

  return (
    <div className="lh-stack">
      <div className={styles.heading}>
        <h1>Recompensas</h1>
        {balance !== null && (
          <p>
            Seu saldo: <strong>{formatPoints(balance)} pontos</strong>
          </p>
        )}
      </div>

      {error && <ErrorNotice error={error} />}
      {redemption && <RedemptionFeedback redemption={redemption} basePath={basePath} />}

      {items.length === 0 ? (
        <EmptyState title="Nenhuma recompensa disponível agora">
          <p>O catálogo é renovado com frequência. Volte em breve.</p>
        </EmptyState>
      ) : (
        <ul className={styles.grid}>
          {items.map((item) => (
            <li key={item.id} className={styles.card}>
              <div className={styles.info}>
                <h2>{item.name}</h2>
                {item.description && <p className="lh-muted">{item.description}</p>}
              </div>
              <div className={styles.stub}>
                <p className={styles.cost}>
                  <strong>{formatPoints(item.pointsCost)}</strong> pontos
                </p>
                <button
                  type="button"
                  className="lh-button"
                  disabled={busy || !item.available || item.affordable !== true}
                  aria-label={`${actionLabel(item)}: ${item.name}`}
                  onClick={() => {
                    reset();
                    setSelected(item);
                  }}
                >
                  {actionLabel(item)}
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}

      {selected && (
        <ConfirmDialog
          item={selected}
          balance={balance}
          onCancel={() => setSelected(null)}
          onConfirm={() => {
            setSelected(null);
            redeem(selected.id);
          }}
        />
      )}
    </div>
  );
}

function actionLabel(item: CatalogItem): string {
  if (!item.available) {
    return 'Esgotado';
  }
  if (item.affordable === null) {
    return 'Saldo indisponível';
  }
  return item.affordable ? 'Resgatar' : `Faltam ${formatPoints(item.missingPoints ?? 0)}`;
}

function RedemptionFeedback({
  redemption,
  basePath,
}: {
  redemption: Redemption;
  basePath: string;
}) {
  if (redemption.status === 'PENDING') {
    return (
      <div className="lh-notice lh-notice--wait" role="status">
        <p>Estamos confirmando o resgate de {redemption.rewardName}…</p>
      </div>
    );
  }
  if (redemption.status === 'REJECTED') {
    return (
      <div className="lh-notice lh-notice--error" role="alert">
        <p>{rejectionLabel(redemption.rejectionReason)}</p>
      </div>
    );
  }
  return (
    <div className="lh-notice lh-notice--ok" role="status">
      <p>
        Resgate confirmado: {redemption.rewardName}, por {formatPoints(redemption.points)} pontos.
      </p>
      <Link to={`${basePath}/resgates`}>Ver meus resgates</Link>
    </div>
  );
}

function ConfirmDialog({
  item,
  balance,
  onCancel,
  onConfirm,
}: {
  item: CatalogItem;
  balance: number | null;
  onCancel: () => void;
  onConfirm: () => void;
}) {
  const dialog = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const element = dialog.current;
    element?.showModal();
    return () => element?.close();
  }, []);

  return (
    <dialog
      ref={dialog}
      className={styles.dialog}
      aria-labelledby="confirm-title"
      onCancel={onCancel}
    >
      <h2 id="confirm-title">Resgatar {item.name}?</h2>
      <p>
        Vamos descontar {formatPoints(item.pointsCost)} pontos.
        {balance !== null && ` Seu saldo fica em ${formatPoints(balance - item.pointsCost)}.`}
      </p>
      <div className={styles.actions}>
        <button type="button" className="lh-button lh-button--quiet" onClick={onCancel}>
          Cancelar
        </button>
        <button type="button" className="lh-button" onClick={onConfirm}>
          Resgatar
        </button>
      </div>
    </dialog>
  );
}
