import type { LoyaltyRequest } from '../auth/authenticated-user';

/** Dados repassados em toda chamada aos microsserviços. */
export interface RequestContext {
  token?: string;
  correlationId?: string;
}

export function contextFrom(request: LoyaltyRequest): RequestContext {
  return { token: request.user?.token, correlationId: request.correlationId };
}
