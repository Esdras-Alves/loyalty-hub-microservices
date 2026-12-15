/** Contratos das APIs dos microsserviços consumidas pelo BFF. */

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AccountSummary {
  customerId: string;
  balance: number;
  pointsExpiringIn30Days: number;
  nextExpiration: string | null;
}

export interface LedgerEntry {
  id: string;
  type: 'CREDIT' | 'DEBIT' | 'EXPIRATION';
  points: number;
  remainingPoints: number;
  expiresAt: string | null;
  sourceId: string;
  createdAt: string;
}

export interface Reward {
  id: string;
  sku: string;
  name: string;
  description: string | null;
  pointsCost: number;
  stock: number;
  imageUrl: string | null;
  active: boolean;
}

export type RedemptionStatus = 'PENDING' | 'CONFIRMED' | 'REJECTED';

export interface Redemption {
  id: string;
  customerId: string;
  rewardId: string;
  rewardName: string;
  points: number;
  status: RedemptionStatus;
  rejectionReason: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CustomerNotification {
  id: string;
  customerId: string;
  type: string;
  channel: string;
  title: string;
  message: string;
  createdAt: string;
}

export interface Purchase {
  id: string;
  partnerId: string;
  externalId: string;
  customerId: string;
  amount: number;
  currency: string;
  points: number;
  createdAt: string;
}

export interface RegisterPurchase {
  partnerId: string;
  externalId: string;
  customerId: string;
  amount: number;
  currency: string;
}

export interface PartnerRule {
  partnerId: string;
  name: string;
  pointsPerCurrencyUnit: number;
  minimumAmount: number;
  active: boolean;
}
