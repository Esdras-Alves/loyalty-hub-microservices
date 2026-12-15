import { IsNotEmpty, IsString, MaxLength } from 'class-validator';

export class RedeemDto {
  @IsString()
  @IsNotEmpty()
  @MaxLength(64)
  rewardId: string;
}
