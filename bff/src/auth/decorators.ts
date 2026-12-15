import { createParamDecorator, ExecutionContext, SetMetadata } from '@nestjs/common';
import type { AuthenticatedUser, LoyaltyRequest, Role } from './authenticated-user';

export const IS_PUBLIC = 'isPublic';
export const IS_OPTIONAL_AUTH = 'isOptionalAuth';
export const ROLES = 'roles';

/** Rota sem autenticação. */
export const Public = () => SetMetadata(IS_PUBLIC, true);

/** Rota pública que personaliza a resposta quando há um token válido. */
export const OptionalAuth = () => SetMetadata(IS_OPTIONAL_AUTH, true);

/** Exige ao menos um dos papéis informados. */
export const Roles = (...roles: Role[]) => SetMetadata(ROLES, roles);

/** Injeta o usuário autenticado. */
export const CurrentUser = createParamDecorator(
  (_data: unknown, context: ExecutionContext): AuthenticatedUser | undefined =>
    context.switchToHttp().getRequest<LoyaltyRequest>().user,
);
