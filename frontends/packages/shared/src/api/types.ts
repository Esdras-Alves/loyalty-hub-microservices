/** Contratos das respostas do BFF. */

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface LedgerEntry {
  id: string;
  type: 'CREDIT' | 'DEBIT' | 'EXPIRATION';
  points: number;
  remainingPoints: number;
  expiresAt: string | null;
  createdAt: string;
}

export type RedemptionStatus = 'PENDING' | 'CONFIRMED' | 'REJECTED';

export interface Redemption {
  id: string;
  rewardId: string;
  rewardName: string;
  points: number;
  status: RedemptionStatus;
  rejectionReason: string | null;
  createdAt: string;
}

export interface CustomerNotification {
  id: string;
  title: string;
  message: string;
  createdAt: string;
}

export type DashboardSection = 'balance' | 'activity' | 'redemptions' | 'notifications';

export interface Dashboard {
  customerId: string;
  balance: { points: number; expiringIn30Days: number; nextExpiration: string | null } | null;
  recentActivity: LedgerEntry[] | null;
  recentRedemptions: Redemption[] | null;
  notifications: CustomerNotification[] | null;
  degraded: DashboardSection[];
}

export interface CatalogItem {
  id: string;
  sku: string;
  name: string;
  description: string | null;
  pointsCost: number;
  stock: number;
  available: boolean;
  affordable: boolean | null;
  missingPoints: number | null;
}

export interface Catalog {
  balance: number | null;
  items: CatalogItem[];
}

export interface PartnerRule {
  partnerId: string;
  name: string;
  pointsPerCurrencyUnit: number;
  minimumAmount: number;
  active: boolean;
}

export interface PurchaseRequest {
  externalId: string;
  customerId: string;
  amount: number;
  currency: string;
}

export interface Purchase extends PurchaseRequest {
  id: string;
  points: number;
  createdAt: string;
}
