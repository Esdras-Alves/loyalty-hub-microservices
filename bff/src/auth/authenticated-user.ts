import type { Request } from 'express';

export type Role = 'customer' | 'partner' | 'admin';

/** Usuário extraído do JWT do Keycloak. */
export interface AuthenticatedUser {
  /** preferred_username: é também o id do cliente nos microsserviços. */
  username: string;
  roles: string[];
  /** Claim partner_id, presente apenas nos tokens de integração de parceiros. */
  partnerId?: string;
  /** Token original, repassado aos microsserviços (token relay). */
  token: string;
}

export interface LoyaltyRequest extends Request {
  user?: AuthenticatedUser;
  correlationId?: string;
}
