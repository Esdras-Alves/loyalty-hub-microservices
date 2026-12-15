export type Role = 'customer' | 'partner' | 'admin';

/** Sessão vista pelos micro-frontends. Eles não conhecem o Keycloak, só esta interface. */
export interface Session {
  username: string;
  displayName: string;
  roles: Role[];
  /** Devolve um access token válido, renovando-o quando preciso. */
  getAccessToken: (options?: { forceRefresh?: boolean }) => Promise<string>;
  /** Encerra a sessão local quando o servidor não a aceita mais. */
  expire: () => void;
}

/**
 * Contrato entre o shell e os micro-frontends: tudo o que um remoto recebe chega por aqui.
 * Mudanças incompatíveis exigem publicar primeiro quem consome.
 */
export interface RemoteAppProps {
  session: Session;
  apiUrl: string;
  /** Prefixo de rota em que o shell montou o remoto; vazio quando ele roda sozinho. */
  basePath: string;
}
