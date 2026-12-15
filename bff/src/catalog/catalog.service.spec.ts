import type { AuthenticatedUser } from '../auth/authenticated-user';
import { DownstreamError } from '../clients/downstream.error';
import type { LoyaltyApiClient } from '../clients/loyalty-api.client';
import type { Reward } from '../clients/types';
import { CatalogService } from './catalog.service';

const reward = (id: string, pointsCost: number, stock = 10): Reward => ({
  id,
  sku: id.toUpperCase(),
  name: id,
  description: null,
  pointsCost,
  stock,
  imageUrl: null,
  active: true,
});

describe('CatalogService', () => {
  const ctx = {};
  let api: jest.Mocked<LoyaltyApiClient>;
  let service: CatalogService;

  beforeEach(() => {
    api = {
      listRewards: jest
        .fn()
        .mockResolvedValue([reward('cafe', 150), reward('fone', 4500), reward('viagem', 25000, 0)]),
      getAccount: jest.fn().mockResolvedValue({ customerId: 'ana', balance: 3000 }),
    } as unknown as jest.Mocked<LoyaltyApiClient>;
    service = new CatalogService(api);
  });

  it('calcula o que o cliente já pode resgatar e quanto falta', async () => {
    const customer: AuthenticatedUser = { username: 'ana', roles: ['customer'], token: 't' };

    const catalog = await service.build(customer, ctx);

    expect(catalog.balance).toBe(3000);
    expect(catalog.items.map((i) => [i.id, i.affordable, i.missingPoints, i.available])).toEqual([
      ['cafe', true, 0, true],
      ['fone', false, 1500, true],
      ['viagem', false, 22000, false],
    ]);
  });

  it('visitante anônimo vê a vitrine sem personalização', async () => {
    const catalog = await service.build(undefined, ctx);

    expect(api.getAccount).not.toHaveBeenCalled();
    expect(catalog.balance).toBeNull();
    expect(catalog.items[0]).toMatchObject({ affordable: null, missingPoints: null });
  });

  it('se o saldo falhar, a vitrine continua disponível', async () => {
    api.getAccount.mockRejectedValue(new DownstreamError('ledger', 0));
    const customer: AuthenticatedUser = { username: 'ana', roles: ['customer'], token: 't' };

    const catalog = await service.build(customer, ctx);

    expect(catalog.items).toHaveLength(3);
    expect(catalog.balance).toBeNull();
  });
});
