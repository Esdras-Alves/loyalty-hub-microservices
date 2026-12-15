import { Controller, Get, Req } from '@nestjs/common';
import type { AuthenticatedUser, LoyaltyRequest } from '../auth/authenticated-user';
import { CurrentUser, OptionalAuth } from '../auth/decorators';
import { contextFrom } from '../clients/request-context';
import { Catalog, CatalogService } from './catalog.service';

@Controller('catalog')
export class CatalogController {
  constructor(private readonly catalog: CatalogService) {}

  @Get()
  @OptionalAuth()
  getCatalog(
    @CurrentUser() user: AuthenticatedUser | undefined,
    @Req() req: LoyaltyRequest,
  ): Promise<Catalog> {
    return this.catalog.build(user, contextFrom(req));
  }
}
