import { Injectable, UnauthorizedException } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import jwt, { JwtPayload } from 'jsonwebtoken';
import { JwksClient } from 'jwks-rsa';
import type { AppConfig } from '../config/configuration';
import type { AuthenticatedUser } from './authenticated-user';

/**
 * Valida a assinatura (chaves públicas do Keycloak via JWKS, com cache) e o emissor do token.
 * O BFF não confia cegamente no gateway: defesa em profundidade.
 */
@Injectable()
export class JwtVerifier {
  private readonly jwks: JwksClient;
  private readonly issuer: string;

  constructor(config: ConfigService<AppConfig, true>) {
    const auth = config.get('auth', { infer: true });
    this.issuer = auth.issuer;
    this.jwks = new JwksClient({ jwksUri: auth.jwksUri, cache: true, rateLimit: true });
  }

  async verify(token: string): Promise<AuthenticatedUser> {
    const decoded = jwt.decode(token, { complete: true });
    if (!decoded || typeof decoded.payload === 'string' || !decoded.header.kid) {
      throw new UnauthorizedException('Token inválido');
    }
    try {
      const key = await this.jwks.getSigningKey(decoded.header.kid);
      const payload = jwt.verify(token, key.getPublicKey(), {
        algorithms: ['RS256'],
        issuer: this.issuer,
      });
      if (typeof payload === 'string') {
        throw new UnauthorizedException('Token inválido');
      }
      return toAuthenticatedUser(payload, token);
    } catch (error) {
      if (error instanceof UnauthorizedException) {
        throw error;
      }
      throw new UnauthorizedException('Token inválido ou expirado');
    }
  }
}

export function toAuthenticatedUser(payload: JwtPayload, token: string): AuthenticatedUser {
  const realmAccess: unknown = payload.realm_access;
  const rawRoles =
    typeof realmAccess === 'object' && realmAccess !== null && 'roles' in realmAccess
      ? realmAccess.roles
      : [];
  const roles = Array.isArray(rawRoles)
    ? rawRoles.filter((role): role is string => typeof role === 'string')
    : [];
  const preferredUsername: unknown = payload.preferred_username;
  const partnerId: unknown = payload.partner_id;
  return {
    username: typeof preferredUsername === 'string' ? preferredUsername : (payload.sub ?? ''),
    roles,
    partnerId: typeof partnerId === 'string' ? partnerId : undefined,
    token,
  };
}
