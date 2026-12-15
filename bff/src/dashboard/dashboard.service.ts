import { Injectable, Logger } from '@nestjs/common';
import type { AuthenticatedUser } from '../auth/authenticated-user';
import { LoyaltyApiClient } from '../clients/loyalty-api.client';
import type { RequestContext } from '../clients/request-context';
import type { CustomerNotification, LedgerEntry, Redemption } from '../clients/types';

export type DashboardSection = 'balance' | 'activity' | 'redemptions' | 'notifications';

export interface Dashboard {
  customerId: string;
  balance: {
    points: number;
    expiringIn30Days: number;
    nextExpiration: string | null;
  } | null;
  recentActivity: LedgerEntry[] | null;
  recentRedemptions: Redemption[] | null;
  notifications: CustomerNotification[] | null;
  /** Seções que não puderam ser carregadas: o front mostra o resto normalmente. */
  degraded: DashboardSection[];
}

const RECENT_ITEMS = 5;

/**
 * Monta a tela inicial do cliente com 4 chamadas paralelas a 3 serviços.
 * Se um serviço falhar, a tela é entregue mesmo assim, com a seção marcada como degradada.
 */
@Injectable()
export class DashboardService {
  private readonly logger = new Logger(DashboardService.name);

  constructor(private readonly api: LoyaltyApiClient) {}

  async build(user: AuthenticatedUser, ctx: RequestContext): Promise<Dashboard> {
    const customerId = user.username;
    const [account, entries, redemptions, notifications] = await Promise.allSettled([
      this.api.getAccount(ctx, customerId),
      this.api.getEntries(ctx, customerId, RECENT_ITEMS),
      this.api.listRedemptions(ctx, customerId, RECENT_ITEMS),
      this.api.listNotifications(ctx, customerId, RECENT_ITEMS),
    ]);

    const degraded: DashboardSection[] = [];
    const valueOf = <T>(section: DashboardSection, result: PromiseSettledResult<T>): T | null => {
      if (result.status === 'fulfilled') {
        return result.value;
      }
      degraded.push(section);
      const reason: unknown = result.reason;
      this.logger.warn(
        `[${ctx.correlationId ?? '-'}] seção '${section}' degradada: ${reason instanceof Error ? reason.message : String(reason)}`,
      );
      return null;
    };

    const accountValue = valueOf('balance', account);
    return {
      customerId,
      balance: accountValue && {
        points: accountValue.balance,
        expiringIn30Days: accountValue.pointsExpiringIn30Days,
        nextExpiration: accountValue.nextExpiration,
      },
      recentActivity: valueOf('activity', entries)?.content ?? null,
      recentRedemptions: valueOf('redemptions', redemptions)?.content ?? null,
      notifications: valueOf('notifications', notifications)?.content ?? null,
      degraded,
    };
  }
}
