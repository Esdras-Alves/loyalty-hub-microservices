import { Module } from '@nestjs/common';
import { RedemptionsController } from './redemptions.controller';

@Module({
  controllers: [RedemptionsController],
})
export class RedemptionsModule {}
