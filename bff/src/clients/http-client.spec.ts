import type { ConfigService } from '@nestjs/config';
import { DownstreamError } from './downstream.error';
import { HttpClient } from './http-client';

describe('HttpClient', () => {
  const config = { get: () => 1000 } as unknown as ConfigService;
  const client = new HttpClient(config as never);
  const fetchMock = jest.fn<Promise<Response>, Parameters<typeof fetch>>();

  beforeEach(() => {
    fetchMock.mockReset();
    global.fetch = fetchMock;
  });

  it('repassa token e correlation id e devolve o JSON', async () => {
    fetchMock.mockResolvedValue(new Response(JSON.stringify({ balance: 10 }), { status: 200 }));

    const body = await client.request<{ balance: number }>('ledger', 'http://ledger/api', {
      token: 'abc',
      correlationId: 'corr-1',
    });

    expect(body).toEqual({ balance: 10 });
    const [, init] = fetchMock.mock.calls[0];
    expect(init?.headers).toMatchObject({
      Authorization: 'Bearer abc',
      'X-Correlation-Id': 'corr-1',
    });
  });

  it('envia corpo JSON em POST', async () => {
    fetchMock.mockResolvedValue(new Response('{}', { status: 202 }));

    await client.request(
      'rewards',
      'http://rewards/api',
      {},
      { method: 'POST', body: { rewardId: 'r1' } },
    );

    const [, init] = fetchMock.mock.calls[0];
    expect(init?.method).toBe('POST');
    expect(init?.body).toBe('{"rewardId":"r1"}');
    expect(init?.headers).toMatchObject({ 'Content-Type': 'application/json' });
  });

  it('converte resposta de erro em DownstreamError com o Problem Details original', async () => {
    const problem = { title: 'Regra de negócio violada', code: 'OUT_OF_STOCK' };
    fetchMock.mockResolvedValue(new Response(JSON.stringify(problem), { status: 422 }));

    const error = await client
      .request('rewards', 'http://rewards/api', {})
      .catch((e: unknown) => e);

    expect(error).toBeInstanceOf(DownstreamError);
    expect(error).toMatchObject({ service: 'rewards', status: 422, body: problem });
  });

  it('converte falha de rede/timeout em status 0', async () => {
    fetchMock.mockRejectedValue(new TypeError('fetch failed'));

    await expect(client.request('ledger', 'http://ledger/api', {})).rejects.toMatchObject({
      service: 'ledger',
      status: 0,
    });
  });
});
