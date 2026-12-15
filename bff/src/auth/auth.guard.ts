import {
  CanActivate,
  ExecutionContext,
  ForbiddenException,
  Injectable,
  UnauthorizedException,
} from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import type { LoyaltyRequest, Role } from './authenticated-user';
import { IS_OPTIONAL_AUTH, IS_PUBLIC, ROLES } from './decorators';
import { JwtVerifier } from './jwt-verifier';

/**
 * Guard global: toda rota exige um JWT válido, exceto as marcadas com @Public / @OptionalAuth.
 * Também verifica os papéis declarados com @Roles.
 */
@Injectable()
export class AuthGuard implements CanActivate {
  constructor(
    private readonly reflector: Reflector,
    private readonly verifier: JwtVerifier,
  ) {}

  async canActivate(context: ExecutionContext): Promise<boolean> {
    const targets = [context.getHandler(), context.getClass()];
    const isPublic = this.reflector.getAllAndOverride<boolean>(IS_PUBLIC, targets) ?? false;
    const isOptional =
      this.reflector.getAllAndOverride<boolean>(IS_OPTIONAL_AUTH, targets) ?? false;
    const request = context.switchToHttp().getRequest<LoyaltyRequest>();

    const token = extractBearerToken(request.headers.authorization);
    if (!token) {
      if (isPublic || isOptional) {
        return true;
      }
      throw new UnauthorizedException('Token de acesso ausente');
    }
    if (isPublic) {
      return true;
    }

    request.user = await this.verifier.verify(token);

    const requiredRoles = this.reflector.getAllAndOverride<Role[] | undefined>(ROLES, targets);
    if (
      requiredRoles?.length &&
      !requiredRoles.some((role) => request.user?.roles.includes(role))
    ) {
      throw new ForbiddenException('Seu perfil não tem acesso a este recurso');
    }
    return true;
  }
}

export function extractBearerToken(header: string | undefined): string | undefined {
  if (!header) {
    return undefined;
  }
  const [scheme, value] = header.split(' ');
  return scheme?.toLowerCase() === 'bearer' && value ? value : undefined;
}
