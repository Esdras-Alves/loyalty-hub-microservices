export interface RemoteDefinition {
  name: string;
  entry: string;
}

export interface RuntimeConfig {
  apiUrl: string;
  auth: { authority: string; clientId: string };
  remotes: RemoteDefinition[];
}

/** Lida em runtime, e não no build: uma única imagem atende local, homologação e produção. */
export async function loadRuntimeConfig(): Promise<RuntimeConfig> {
  const response = await fetch('/config.json', { cache: 'no-store' });
  if (!response.ok) {
    throw new Error(`Não foi possível ler /config.json (HTTP ${response.status})`);
  }
  return (await response.json()) as RuntimeConfig;
}
