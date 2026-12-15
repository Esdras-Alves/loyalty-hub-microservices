import type { Role, Session } from '../contract';

export function fakeSession(overrides: Partial<Session> = {}): Session {
  return {
    username: 'ana',
    displayName: 'Ana',
    roles: ['customer'] as Role[],
    getAccessToken: jest.fn(() => Promise.resolve('token-ana')),
    expire: jest.fn(),
    ...overrides,
  };
}

export interface FakeReply {
  status?: number;
  body?: unknown;
}

type Handler = FakeReply | ((request: { body: unknown }) => FakeReply);

/** Simula o gateway: cada rota ("GET /bff/...") responde com o que o teste definir. */
export function mockApi(routes: Record<string, Handler>): jest.Mock {
  const fetchMock = jest.fn((url: string, init: RequestInit = {}) => {
    const key = `${init.method ?? 'GET'} ${url.replace('http://api.test', '')}`;
    const handler = routes[key];
    if (!handler) {
      return Promise.reject(new TypeError(`Rota sem resposta no teste: ${key}`));
    }
    const body: unknown = typeof init.body === 'string' ? JSON.parse(init.body) : undefined;
    const { status = 200, body: payload = {} } =
      typeof handler === 'function' ? handler({ body }) : handler;
    return Promise.resolve({
      ok: status < 400,
      status,
      json: () => Promise.resolve(payload),
    });
  });
  globalThis.fetch = fetchMock as unknown as typeof fetch;
  return fetchMock;
}
