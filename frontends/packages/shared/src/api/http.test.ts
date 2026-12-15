import { fakeSession, mockApi } from '../testing';
import { ApiError, createApiClient } from './http';

const headersOf = (mock: jest.Mock, call: number) =>
  (mock.mock.calls[call] as [string, { headers: Record<string, string> }])[1].headers;

describe('createApiClient', () => {
  it('envia o token da sessão e um correlation id', async () => {
    const fetchMock = mockApi({ 'GET /bff/catalog': { body: { items: [] } } });

    await createApiClient('http://api.test', fakeSession()).get('/bff/catalog');

    expect(headersOf(fetchMock, 0)).toMatchObject({
      Authorization: 'Bearer token-ana',
      'X-Correlation-Id': expect.stringMatching(/^[0-9a-f-]{36}$/) as string,
    });
  });

  it('num 401, renova o token e repete com o mesmo correlation id', async () => {
    const replies = [{ status: 401 }, { body: { ok: true } }];
    const fetchMock = mockApi({ 'GET /x': () => replies.shift()! });
    const session = fakeSession();

    await expect(createApiClient('http://api.test', session).get('/x')).resolves.toEqual({
      ok: true,
    });

    expect(session.getAccessToken).toHaveBeenLastCalledWith({ forceRefresh: true });
    expect(headersOf(fetchMock, 1)['X-Correlation-Id']).toBe(
      headersOf(fetchMock, 0)['X-Correlation-Id'],
    );
    expect(session.expire).not.toHaveBeenCalled();
  });

  it('encerra a sessão se o servidor recusar também o token renovado', async () => {
    mockApi({ 'GET /x': { status: 401 } });
    const session = fakeSession();

    await expect(createApiClient('http://api.test', session).get('/x')).rejects.toMatchObject({
      status: 401,
    });
    expect(session.expire).toHaveBeenCalledTimes(1);
  });

  it('repassa a mensagem e o código do Problem Details', async () => {
    mockApi({
      'POST /r': { status: 422, body: { detail: 'Fone esgotado', code: 'OUT_OF_STOCK' } },
    });

    await expect(
      createApiClient('http://api.test', fakeSession()).post('/r', {}),
    ).rejects.toMatchObject({ message: 'Fone esgotado', code: 'OUT_OF_STOCK', status: 422 });
  });

  it('explica a falha de rede sem mostrar detalhe técnico', async () => {
    mockApi({});

    const failure = createApiClient('http://api.test', fakeSession()).get('/offline');

    await expect(failure).rejects.toBeInstanceOf(ApiError);
    await expect(failure).rejects.toMatchObject({
      status: 0,
      message: 'Não conseguimos falar com o servidor. Verifique sua conexão.',
    });
  });
});
