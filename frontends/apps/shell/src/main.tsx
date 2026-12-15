import '@fontsource-variable/figtree';
import { loadRuntimeConfig } from '@loyalty/shared';
import { AuthProvider, createAuthClient } from '@loyalty/shared/auth';
import '@loyalty/shared/styles.css';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router';
import { configureRemotes } from './remotes';
import { Shell } from './Shell';

const root = createRoot(document.getElementById('root')!);

async function start(): Promise<void> {
  const config = await loadRuntimeConfig();
  configureRemotes(config.remotes);
  const client = await createAuthClient(config);
  root.render(
    <StrictMode>
      <AuthProvider client={client}>
        <BrowserRouter>
          <Shell apiUrl={config.apiUrl} />
        </BrowserRouter>
      </AuthProvider>
    </StrictMode>,
  );
}

start().catch((error: unknown) => {
  console.error('Falha ao iniciar o shell', error);
  root.render(
    <main className="lh-page" role="alert">
      <h1>Não foi possível abrir o Loyalty Hub</h1>
      <p>Recarregue a página em alguns instantes.</p>
    </main>,
  );
});
