import { Injectable } from '@nestjs/common';
import type { AuthenticatedUser } from '../auth/authenticated-user';
import { LoyaltyApiClient } from '../clients/loyalty-api.client';
import type { RequestContext } from '../clients/request-context';
import type { Reward } from '../clients/types';

export interface CatalogItem extends Reward {
  available: boolean;
  /** null quando o visitante não está logado ou o saldo não pôde ser consultado. */
  affordable: boolean | null;
  missingPoints: number | null;
}

export interface Catalog {
  balance: number | null;
  items: CatalogItem[];
}

/**
 * Vitrine de recompensas. Para um cliente logado, indica o que ele já consegue resgatar
 * e quantos pontos faltam para o restante: regra de apresentação que fica no BFF, não no front.
 */
@Injectable()
export class CatalogService {
  constructor(private readonly api: LoyaltyApiClient) {}

  async build(user: AuthenticatedUser | undefined, ctx: RequestContext): Promise<Catalog> {
    const isCustomer = user?.roles.includes('customer') ?? false;
    const [rewards, account] = await Promise.all([
      this.api.listRewards(ctx),
      isCustomer && user
        ? this.api.getAccount(ctx, user.username).catch(() => null)
        : Promise.resolve(null),
    ]);
    const balance = account?.balance ?? null;

    return {
      balance,
      items: rewards.map((reward) => ({
        ...reward,
        available: reward.stock > 0,
        affordable: balance === null ? null : balance >= reward.pointsCost,
        missingPoints: balance === null ? null : Math.max(0, reward.pointsCost - balance),
      })),
    };
  }
}
