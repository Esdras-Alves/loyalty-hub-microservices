import { IsNotEmpty, IsNumber, IsPositive, IsString, Matches, MaxLength } from 'class-validator';

export class PartnerPurchaseDto {
  @IsString()
  @IsNotEmpty()
  @MaxLength(64)
  externalId: string;

  @IsString()
  @IsNotEmpty()
  @MaxLength(64)
  customerId: string;

  @IsNumber({ maxDecimalPlaces: 2 })
  @IsPositive()
  amount: number;

  @Matches(/^[A-Z]{3}$/, { message: 'currency deve ser um código ISO 4217, ex.: BRL' })
  currency: string;
}
