import type { User, UserManager } from 'oidc-client-ts';
import { createSession, rolesFrom, safeReturnPath } from './authClient';

const tokenWith = (claims: object) =>
  `h.${Buffer.from(JSON.stringify(claims)).toString('base64url')}.s`;

describe('rolesFrom', () => {
  it('lê só os papéis que o portal conhece', () => {
    const token = tokenWith({
      name: 'João Conceição',
      realm_access: { roles: ['offline_access', 'customer'] },
    });
    expect(rolesFrom(token)).toEqual(['customer']);
  });

  it('não concede papel algum a um token ilegível', () => {
    expect(rolesFrom('lixo')).toEqual([]);
  });
});

describe('safeReturnPath', () => {
  it.each([
    ['/conta/resgates', '/conta/resgates'],
    ['//evil.com', '/'],
    ['/\\evil.com', '/'],
    ['https://evil.com', '/'],
    ['/callback', '/'],
    [undefined, '/'],
  ])('%s -> %s', (state, expected) => {
    expect(safeReturnPath(state)).toBe(expected);
  });
});

describe('createSession', () => {
  const user = {
    access_token: tokenWith({ realm_access: { roles: ['partner'] } }),
    profile: { sub: '1', preferred_username: 'carla', given_name: 'Carla' },
    expired: false,
  } as unknown as User;

  const managerWith = (overrides: Partial<Record<keyof UserManager, unknown>>) =>
    ({
      getUser: jest.fn(() => Promise.resolve(user)),
      signinSilent: jest.fn(() => Promise.resolve({ ...user, access_token: 'novo' })),
      removeUser: jest.fn(() => Promise.resolve()),
      ...overrides,
    }) as unknown as UserManager;

  it('monta a sessão e reaproveita o token válido', async () => {
    const manager = managerWith({});
    const session = createSession(manager, user);

    expect(session).toMatchObject({ username: 'carla', displayName: 'Carla', roles: ['partner'] });
    await expect(session.getAccessToken()).resolves.toBe(user.access_token);
    expect(manager.signinSilent).not.toHaveBeenCalled();
  });

  it('renova o token vencido', async () => {
    const manager = managerWith({ getUser: () => Promise.resolve({ ...user, expired: true }) });
    await expect(createSession(manager, user).getAccessToken()).resolves.toBe('novo');
  });

  it('encerra a sessão quando não dá para renovar', async () => {
    const manager = managerWith({ signinSilent: () => Promise.reject(new Error('expirou')) });

    await expect(
      createSession(manager, user).getAccessToken({ forceRefresh: true }),
    ).rejects.toMatchObject({ status: 401 });
    expect(manager.removeUser).toHaveBeenCalled();
  });
});
