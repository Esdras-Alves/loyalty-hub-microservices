import { Body, Controller, Get, HttpCode, HttpStatus, Param, Post, Req } from '@nestjs/common';
import type { AuthenticatedUser, LoyaltyRequest } from '../auth/authenticated-user';
import { CurrentUser, Roles } from '../auth/decorators';
import { LoyaltyApiClient } from '../clients/loyalty-api.client';
import { contextFrom } from '../clients/request-context';
import type { PageResponse, Redemption } from '../clients/types';
import { RedeemDto } from './redeem.dto';

@Controller('redemptions')
@Roles('customer')
export class RedemptionsController {
  constructor(private readonly api: LoyaltyApiClient) {}

  /** O cliente nunca informa o próprio id: ele vem do token. */
  @Post()
  @HttpCode(HttpStatus.ACCEPTED)
  redeem(
    @CurrentUser() user: AuthenticatedUser,
    @Body() body: RedeemDto,
    @Req() req: LoyaltyRequest,
  ): Promise<Redemption> {
    return this.api.requestRedemption(contextFrom(req), user.username, body.rewardId);
  }

  @Get()
  list(
    @CurrentUser() user: AuthenticatedUser,
    @Req() req: LoyaltyRequest,
  ): Promise<PageResponse<Redemption>> {
    return this.api.listRedemptions(contextFrom(req), user.username, 20);
  }

  @Get(':id')
  get(@Param('id') id: string, @Req() req: LoyaltyRequest): Promise<Redemption> {
    return this.api.getRedemption(contextFrom(req), id);
  }
}
