import { Global, Module } from '@nestjs/common';
import { HttpClient } from './http-client';
import { LoyaltyApiClient } from './loyalty-api.client';

@Global()
@Module({
  providers: [HttpClient, LoyaltyApiClient],
  exports: [LoyaltyApiClient],
})
export class ClientsModule {}
