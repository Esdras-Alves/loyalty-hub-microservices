import type { ReactNode } from 'react';
import { ApiError } from '../api/http';

export function ErrorNotice({ error, onRetry }: { error: unknown; onRetry?: () => void }) {
  const message = error instanceof Error ? error.message : 'Algo deu errado. Tente novamente.';
  const correlationId = error instanceof ApiError ? error.correlationId : '';
  return (
    <div className="lh-notice lh-notice--error" role="alert">
      <p>{message}</p>
      {correlationId && (
        <p className="lh-muted">
          Código para o suporte: <code>{correlationId}</code>
        </p>
      )}
      {onRetry && (
        <button type="button" className="lh-button lh-button--quiet" onClick={onRetry}>
          Tentar de novo
        </button>
      )}
    </div>
  );
}

export function Loading({ label = 'Carregando' }: { label?: string }) {
  return (
    <p className="lh-loading" role="status">
      {label}…
    </p>
  );
}

export function EmptyState({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="lh-empty">
      <p className="lh-empty__title">{title}</p>
      {children}
    </div>
  );
}

export function Panel({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="lh-panel" aria-label={title}>
      <h2>{title}</h2>
      {children}
    </section>
  );
}
