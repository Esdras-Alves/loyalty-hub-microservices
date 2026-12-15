import { StrictMode, type ComponentType } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Route, Routes } from 'react-router';
import { loadRuntimeConfig } from '../config';
import type { RemoteAppProps } from '../contract';
import { AuthProvider, useAuth } from './AuthProvider';
import { createAuthClient } from './authClient';

function StandaloneApp({ App, apiUrl }: { App: ComponentType<RemoteAppProps>; apiUrl: string }) {
  const { session, signIn } = useAuth();
  if (!session) {
    return (
      <main className="lh-page">
        <button type="button" className="lh-button" onClick={() => void signIn()}>
          Entrar para abrir este módulo
        </button>
      </main>
    );
  }
  return (
    <main className="lh-page">
      <Routes>
        <Route path="/*" element={<App session={session} apiUrl={apiUrl} basePath="" />} />
      </Routes>
    </main>
  );
}

/** Roda um micro-frontend sem o shell, para o time dele desenvolver e testar isolado. */
export async function renderStandalone(App: ComponentType<RemoteAppProps>): Promise<void> {
  const config = await loadRuntimeConfig();
  const client = await createAuthClient(config);
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <AuthProvider client={client}>
        <BrowserRouter>
          <StandaloneApp App={App} apiUrl={config.apiUrl} />
        </BrowserRouter>
      </AuthProvider>
    </StrictMode>,
  );
}
