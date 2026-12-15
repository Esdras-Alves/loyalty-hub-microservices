import { Controller, Get, Req } from '@nestjs/common';
import type { AuthenticatedUser, LoyaltyRequest } from '../auth/authenticated-user';
import { CurrentUser, Roles } from '../auth/decorators';
import { contextFrom } from '../clients/request-context';
import { Dashboard, DashboardService } from './dashboard.service';

@Controller('me')
@Roles('customer')
export class DashboardController {
  constructor(private readonly dashboard: DashboardService) {}

  /** Tudo que a tela "Minha Conta" precisa, em uma única chamada. */
  @Get('dashboard')
  getDashboard(
    @CurrentUser() user: AuthenticatedUser,
    @Req() req: LoyaltyRequest,
  ): Promise<Dashboard> {
    return this.dashboard.build(user, contextFrom(req));
  }
}
