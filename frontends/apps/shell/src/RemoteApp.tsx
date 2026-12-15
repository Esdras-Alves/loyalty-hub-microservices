import { Loading, type RemoteAppProps } from '@loyalty/shared';
import { Component, useEffect, useState, type ComponentType, type ReactNode } from 'react';
import { loadRemoteApp } from './remotes';

interface RemoteProps extends RemoteAppProps {
  name: string;
  title: string;
}

/**
 * Isola cada micro-frontend: se um deles estiver fora do ar ou quebrar ao renderizar,
 * o erro fica contido aqui e o resto do portal continua funcionando.
 */
export function RemoteApp(props: RemoteProps) {
  const [attempt, setAttempt] = useState(0);
  return (
    <RemoteLoader
      key={attempt}
      {...props}
      attempt={attempt}
      onRetry={() => setAttempt((current) => current + 1)}
    />
  );
}

type LoaderState =
  | { status: 'loading' }
  | { status: 'failed' }
  | { status: 'ready'; App: ComponentType<RemoteAppProps> };

function RemoteLoader({
  name,
  attempt,
  title,
  onRetry,
  ...appProps
}: RemoteProps & { attempt: number; onRetry: () => void }) {
  const [state, setState] = useState<LoaderState>({ status: 'loading' });

  useEffect(() => {
    let active = true;
    loadRemoteApp(name, attempt).then(
      (module) => {
        if (active) {
          setState({ status: 'ready', App: module.default });
        }
      },
      (error: unknown) => {
        console.error(`Falha ao carregar o micro-frontend '${name}'`, error);
        if (active) {
          setState({ status: 'failed' });
        }
      },
    );
    return () => {
      active = false;
    };
  }, [name, attempt]);

  if (state.status === 'loading') {
    return <Loading label={`Abrindo ${title}`} />;
  }
  const failure = <RemoteFailure title={title} onRetry={onRetry} />;
  if (state.status === 'failed') {
    return failure;
  }
  const { App } = state;
  return (
    <RemoteErrorBoundary fallback={failure}>
      <App {...appProps} />
    </RemoteErrorBoundary>
  );
}

function RemoteFailure({ title, onRetry }: { title: string; onRetry: () => void }) {
  return (
    <div className="lh-notice lh-notice--error" role="alert">
      <h1>{title} está fora do ar</h1>
      <p>As outras áreas do portal continuam funcionando.</p>
      <button type="button" className="lh-button lh-button--quiet" onClick={onRetry}>
        Tentar de novo
      </button>
    </div>
  );
}

class RemoteErrorBoundary extends Component<
  { fallback: ReactNode; children: ReactNode },
  { failed: boolean }
> {
  override state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  override render() {
    return this.state.failed ? this.props.fallback : this.props.children;
  }
}
