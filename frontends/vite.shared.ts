import { federation } from '@module-federation/vite';
import react from '@vitejs/plugin-react';
import { defineConfig, type UserConfig } from 'vite';

interface AppOptions {
  name: string;
  port: number;
  /** Módulos oferecidos ao shell. O shell não expõe nada. */
  exposes?: Record<string, string>;
}

/** Configuração comum aos micro-frontends: garante as mesmas versões compartilhadas em todos. */
export function defineApp({ name, port, exposes }: AppOptions): UserConfig {
  return defineConfig({
    plugins: [
      react(),
      federation({
        name,
        filename: 'remoteEntry.js',
        exposes: exposes ?? {},
        // Os remotos são registrados em runtime (config.json): a mesma imagem serve a qualquer ambiente.
        remotes: {},
        // Uma instância só: hooks e o contexto do roteador precisam atravessar shell e remotos.
        shared: {
          react: { singleton: true, requiredVersion: '^19.0.0' },
          'react-dom': { singleton: true, requiredVersion: '^19.0.0' },
          'react-router': { singleton: true, requiredVersion: '^7.0.0' },
        },
        dts: false,
      }),
    ],
    server: { port, strictPort: true, origin: `http://localhost:${port}`, cors: true },
    preview: { port, strictPort: true, cors: true },
    build: { target: 'esnext' },
    experimental: {
      // Chunks e CSS relativos ao próprio remoteEntry: o remoto carrega de qualquer domínio ou CDN.
      renderBuiltUrl: (_file, { hostType }) =>
        hostType === 'html' ? undefined : { relative: true },
    },
  });
}
