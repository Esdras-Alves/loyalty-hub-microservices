import { UserManager, WebStorageStateStore, type User } from 'oidc-client-ts';
import type { RuntimeConfig } from '../config';
import { ApiError } from '../api/http';
import type { Role, Session } from '../contract';

const CALLBACK_PATH = '/callback';
const ROLES: readonly Role[] = ['customer', 'partner', 'admin'];

export interface AuthClient {
  initialUser: User | null;
  manager: UserManager;
}

/**
 * Prepara o login com Keycloak (Authorization Code + PKCE) antes do primeiro render.
 * Concluir o callback fora do React evita que o StrictMode use o mesmo código duas vezes.
 */
export async function createAuthClient({ auth }: RuntimeConfig): Promise<AuthClient> {
  const { origin } = window.location;
  const manager = new UserManager({
    authority: auth.authority,
    client_id: auth.clientId,
    redirect_uri: `${origin}${CALLBACK_PATH}`,
    post_logout_redirect_uri: `${origin}/`,
    scope: 'openid profile',
    automaticSilentRenew: true,
    userStore: new WebStorageStateStore({ store: window.sessionStorage }),
  });

  if (window.location.pathname === CALLBACK_PATH) {
    const user = await manager.signinCallback().catch(() => undefined);
    window.history.replaceState(null, '', safeReturnPath(user?.state));
    return { manager, initialUser: user ?? null };
  }

  const stored = await manager.getUser();
  if (stored?.expired) {
    const renewed = await manager.signinSilent().catch(() => null);
    if (!renewed) {
      await manager.removeUser();
    }
    return { manager, initialUser: renewed };
  }
  return { manager, initialUser: stored };
}

/** Só aceita caminhos internos, para o retorno do login não virar um redirecionamento aberto. */
export function safeReturnPath(state: unknown): string {
  return typeof state === 'string' && /^\/(?![/\\])/.test(state) && state !== CALLBACK_PATH
    ? state
    : '/';
}

/** Os papéis vêm do access token. Aqui servem só para montar a tela: quem autoriza é o back-end. */
export function rolesFrom(accessToken: string): Role[] {
  try {
    const payload = accessToken.split('.')[1] ?? '';
    const bytes = Uint8Array.from(atob(payload.replace(/-/g, '+').replace(/_/g, '/')), (char) =>
      char.charCodeAt(0),
    );
    const claims = JSON.parse(new TextDecoder().decode(bytes)) as {
      realm_access?: { roles?: string[] };
    };
    return ROLES.filter((role) => claims.realm_access?.roles?.includes(role));
  } catch {
    return [];
  }
}

export function createSession(manager: UserManager, user: User): Session {
  const username = user.profile.preferred_username ?? user.profile.sub;
  const expire = () => void manager.removeUser();
  return {
    username,
    displayName: user.profile.given_name ?? username,
    roles: rolesFrom(user.access_token),
    expire,
    getAccessToken: async ({ forceRefresh = false } = {}) => {
      const current = await manager.getUser();
      if (current && !current.expired && !forceRefresh) {
        return current.access_token;
      }
      const renewed = await manager.signinSilent().catch(() => null);
      if (!renewed) {
        expire();
        throw new ApiError(401, 'Sua sessão expirou. Entre novamente.', '');
      }
      return renewed.access_token;
    },
  };
}
