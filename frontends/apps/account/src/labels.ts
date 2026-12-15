import type { LedgerEntry, RedemptionStatus } from '@loyalty/shared';

export const STATUS_LABELS: Record<RedemptionStatus, string> = {
  PENDING: 'Em processamento',
  CONFIRMED: 'Confirmado',
  REJECTED: 'Recusado',
};

export const ENTRY_LABELS: Record<LedgerEntry['type'], string> = {
  CREDIT: 'Pontos de compra',
  DEBIT: 'Resgate',
  EXPIRATION: 'Pontos vencidos',
};

const REJECTION_LABELS: Record<string, string> = {
  INSUFFICIENT_BALANCE: 'Seu saldo não cobria este resgate. Nenhum ponto foi descontado.',
};

export const rejectionLabel = (reason: string | null): string =>
  REJECTION_LABELS[reason ?? ''] ?? 'O resgate não foi aprovado. Nenhum ponto foi descontado.';
