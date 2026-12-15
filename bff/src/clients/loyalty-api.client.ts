import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import type { AppConfig } from '../config/configuration';
import { HttpClient } from './http-client';
import type { RequestContext } from './request-context';
import type {
  AccountSummary,
  CustomerNotification,
  LedgerEntry,
  PageResponse,
  PartnerRule,
  Purchase,
  Redemption,
  RegisterPurchase,
  Reward,
} from './types';

/** Fachada tipada sobre as APIs REST dos microsserviços. */
@Injectable()
export class LoyaltyApiClient {
  private readonly services: AppConfig['services'];

  constructor(
    private readonly http: HttpClient,
    config: ConfigService<AppConfig, true>,
  ) {
    this.services = config.get('services', { infer: true });
  }

  getAccount(ctx: RequestContext, customerId: string): Promise<AccountSummary> {
    return this.http.request(
      'ledger',
      `${this.services.ledger}/api/v1/accounts/${enc(customerId)}`,
      ctx,
    );
  }

  getEntries(
    ctx: RequestContext,
    customerId: string,
    size: number,
  ): Promise<PageResponse<LedgerEntry>> {
    return this.http.request(
      'ledger',
      `${this.services.ledger}/api/v1/accounts/${enc(customerId)}/entries?size=${size}`,
      ctx,
    );
  }

  listRewards(ctx: RequestContext): Promise<Reward[]> {
    return this.http.request('rewards', `${this.services.rewards}/api/v1/rewards`, ctx);
  }

  listRedemptions(
    ctx: RequestContext,
    customerId: string,
    size: number,
  ): Promise<PageResponse<Redemption>> {
    return this.http.request(
      'rewards',
      `${this.services.rewards}/api/v1/redemptions?customerId=${enc(customerId)}&size=${size}`,
      ctx,
    );
  }

  getRedemption(ctx: RequestContext, id: string): Promise<Redemption> {
    return this.http.request(
      'rewards',
      `${this.services.rewards}/api/v1/redemptions/${enc(id)}`,
      ctx,
    );
  }

  requestRedemption(
    ctx: RequestContext,
    customerId: string,
    rewardId: string,
  ): Promise<Redemption> {
    return this.http.request('rewards', `${this.services.rewards}/api/v1/redemptions`, ctx, {
      method: 'POST',
      body: { customerId, rewardId },
    });
  }

  listNotifications(
    ctx: RequestContext,
    customerId: string,
    size: number,
  ): Promise<PageResponse<CustomerNotification>> {
    return this.http.request(
      'notification',
      `${this.services.notification}/api/v1/notifications?customerId=${enc(customerId)}&size=${size}`,
      ctx,
    );
  }

  registerPurchase(ctx: RequestContext, purchase: RegisterPurchase): Promise<Purchase> {
    return this.http.request('accrual', `${this.services.accrual}/api/v1/purchases`, ctx, {
      method: 'POST',
      body: purchase,
    });
  }

  getPartnerRule(ctx: RequestContext, partnerId: string): Promise<PartnerRule> {
    return this.http.request(
      'accrual',
      `${this.services.accrual}/api/v1/partners/${enc(partnerId)}`,
      ctx,
    );
  }
}

const enc = encodeURIComponent;
