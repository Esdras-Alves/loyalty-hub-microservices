import { Body, Controller, ForbiddenException, Get, Post, Req } from '@nestjs/common';
import type { AuthenticatedUser, LoyaltyRequest } from '../auth/authenticated-user';
import { CurrentUser, Roles } from '../auth/decorators';
import { LoyaltyApiClient } from '../clients/loyalty-api.client';
import { contextFrom } from '../clients/request-context';
import type { PartnerRule, Purchase } from '../clients/types';
import { PartnerPurchaseDto } from './partner-purchase.dto';

/** Endpoints do Portal do Parceiro. O parceiro é sempre o do token (claim partner_id). */
@Controller('partner')
@Roles('partner')
export class PartnerController {
  constructor(private readonly api: LoyaltyApiClient) {}

  @Get('rule')
  getRule(
    @CurrentUser() user: AuthenticatedUser,
    @Req() req: LoyaltyRequest,
  ): Promise<PartnerRule> {
    return this.api.getPartnerRule(contextFrom(req), partnerIdOf(user));
  }

  @Post('purchases')
  registerPurchase(
    @CurrentUser() user: AuthenticatedUser,
    @Body() body: PartnerPurchaseDto,
    @Req() req: LoyaltyRequest,
  ): Promise<Purchase> {
    return this.api.registerPurchase(contextFrom(req), { ...body, partnerId: partnerIdOf(user) });
  }
}

function partnerIdOf(user: AuthenticatedUser): string {
  if (!user.partnerId) {
    throw new ForbiddenException('Token sem partner_id');
  }
  return user.partnerId;
}
