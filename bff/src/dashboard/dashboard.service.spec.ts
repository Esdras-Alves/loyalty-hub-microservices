import type { AuthenticatedUser } from '../auth/authenticated-user';
import { DownstreamError } from '../clients/downstream.error';
import type { LoyaltyApiClient } from '../clients/loyalty-api.client';
import type { PageResponse } from '../clients/types';
import { DashboardService } from './dashboard.service';

const page = <T>(content: T[]): PageResponse<T> => ({
  content,
  page: 0,
  size: 5,
  totalElements: content.length,
  totalPages: 1,
});

describe('DashboardService', () => {
  const user: AuthenticatedUser = { username: 'ana', roles: ['customer'], token: 't' };
  const ctx = { token: 't', correlationId: 'c-1' };
  let api: jest.Mocked<LoyaltyApiClient>;
  let service: DashboardService;

  beforeEach(() => {
    api = {
      getAccount: jest.fn().mockResolvedValue({
        customerId: 'ana',
        balance: 3000,
        pointsExpiringIn30Days: 200,
        nextExpiration: '2027-01-10T00:00:00Z',
      }),
      getEntries: jest.fn().mockResolvedValue(page([{ id: 'e1', type: 'CREDIT', points: 3000 }])),
      listRedemptions: jest.fn().mockResolvedValue(page([])),
      listNotifications: jest
        .fn()
        .mockResolvedValue(page([{ id: 'n1', title: 'Você ganhou 3.000 pontos!' }])),
    } as unknown as jest.Mocked<LoyaltyApiClient>;
    service = new DashboardService(api);
  });

  it('agrega as quatro seções usando o cliente do token', async () => {
    const dashboard = await service.build(user, ctx);

    expect(dashboard).toMatchObject({
      customerId: 'ana',
      balance: { points: 3000, expiringIn30Days: 200, nextExpiration: '2027-01-10T00:00:00Z' },
      recentActivity: [{ id: 'e1' }],
      recentRedemptions: [],
      notifications: [{ id: 'n1' }],
      degraded: [],
    });
    expect(api.getAccount).toHaveBeenCalledWith(ctx, 'ana');
    expect(api.listNotifications).toHaveBeenCalledWith(ctx, 'ana', 5);
  });

  it('entrega a tela mesmo com um serviço fora do ar (degradação parcial)', async () => {
    api.listNotifications.mockRejectedValue(new DownstreamError('notification', 0));
    api.getEntries.mockRejectedValue(new DownstreamError('ledger', 500));

    const dashboard = await service.build(user, ctx);

    expect(dashboard.balance?.points).toBe(3000);
    expect(dashboard.notifications).toBeNull();
    expect(dashboard.recentActivity).toBeNull();
    expect(dashboard.degraded).toEqual(['activity', 'notifications']);
  });
});
