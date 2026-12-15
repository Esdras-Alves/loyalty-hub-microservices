import type { RemoteAppProps, RemoteDefinition } from '@loyalty/shared';
import { loadRemote, registerRemotes } from '@module-federation/runtime';
import type { ComponentType } from 'react';

type RemoteModule = { default: ComponentType<RemoteAppProps> };

let definitions: RemoteDefinition[] = [];

export function configureRemotes(remotes: RemoteDefinition[]): void {
  definitions = remotes;
  registerRemotes(remotes.map((remote) => ({ ...remote, type: 'module' as const })));
}

/**
 * Carrega o módulo exposto por um micro-frontend.
 * Ao tentar de novo, muda a URL: o navegador guarda a falha de um import() e não a refaz.
 */
export async function loadRemoteApp(name: string, attempt = 0): Promise<RemoteModule> {
  const definition = definitions.find((remote) => remote.name === name);
  if (attempt > 0 && definition) {
    registerRemotes(
      [{ name, entry: `${definition.entry}?retry=${attempt}`, type: 'module' as const }],
      { force: true },
    );
  }
  const module = await loadRemote<RemoteModule>(`${name}/App`);
  if (!module) {
    throw new Error(`O micro-frontend '${name}' não expôs ./App`);
  }
  return module;
}
