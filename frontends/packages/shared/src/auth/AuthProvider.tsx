import type { User } from 'oidc-client-ts';
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import type { Session } from '../contract';
import { createSession, type AuthClient } from './authClient';

interface AuthState {
  session: Session | null;
  signIn: (returnTo?: string) => Promise<void>;
  signOut: () => Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ client, children }: { client: AuthClient; children: ReactNode }) {
  const { manager } = client;
  const [user, setUser] = useState<User | null>(client.initialUser);

  useEffect(() => {
    const removeLoaded = manager.events.addUserLoaded(setUser);
    const removeUnloaded = manager.events.addUserUnloaded(() => setUser(null));
    return () => {
      removeLoaded();
      removeUnloaded();
    };
  }, [manager]);

  const session = useMemo(() => (user ? createSession(manager, user) : null), [manager, user]);
  const signIn = useCallback(
    (returnTo = window.location.pathname) => manager.signinRedirect({ state: returnTo }),
    [manager],
  );
  const signOut = useCallback(() => manager.signoutRedirect(), [manager]);
  const value = useMemo(() => ({ session, signIn, signOut }), [session, signIn, signOut]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const auth = useContext(AuthContext);
  if (!auth) {
    throw new Error('useAuth precisa estar dentro de <AuthProvider>');
  }
  return auth;
}
