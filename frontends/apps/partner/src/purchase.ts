import type { PartnerRule, PurchaseRequest } from '@loyalty/shared';

export interface PurchaseFields {
  externalId: string;
  customerId: string;
  amount: string;
}

export type PurchaseErrors = Partial<Record<keyof PurchaseFields, string>>;

const BRAZILIAN = /^(\d{1,3}(\.\d{3})+|\d+)(,\d{1,2})?$/;
const PLAIN = /^\d+\.\d{1,2}$/;

/** Aceita o formato brasileiro ("1.234,56") e o decimal com ponto ("1234.56"). */
export function parseAmount(input: string): number | null {
  const text = input.trim();
  if (BRAZILIAN.test(text)) {
    return Number(text.replace(/\./g, '').replace(',', '.')) || null;
  }
  return PLAIN.test(text) ? Number(text) || null : null;
}

/** Prévia com a mesma conta do accrual-service (arredonda para baixo). O valor oficial é o da API. */
export function previewPoints(rule: PartnerRule, amount: number | null): number {
  if (amount === null || !rule.active || amount < rule.minimumAmount) {
    return 0;
  }
  // Em centavos, e aparando o resíduo binário: 0,29 × 100 daria 28,999… e perderia um ponto.
  const exact = (Math.round(amount * 100) * rule.pointsPerCurrencyUnit) / 100;
  return Math.floor(Number(exact.toFixed(6)));
}

export function validate(
  fields: PurchaseFields,
): { request: PurchaseRequest } | { errors: PurchaseErrors } {
  const externalId = fields.externalId.trim();
  const customerId = fields.customerId.trim();
  const amount = parseAmount(fields.amount);
  if (externalId && customerId && amount !== null) {
    return { request: { externalId, customerId, amount, currency: 'BRL' } };
  }
  const errors: PurchaseErrors = {};
  if (!externalId) {
    errors.externalId = 'Informe o número do pedido.';
  }
  if (!customerId) {
    errors.customerId = 'Informe o usuário do cliente.';
  }
  if (amount === null) {
    errors.amount = 'Informe um valor maior que zero, como 150,00.';
  }
  return { errors };
}
