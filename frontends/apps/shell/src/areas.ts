import type { Role } from '@loyalty/shared';

export interface Area {
  remote: string;
  path: string;
  title: string;
  role: Role;
}

/** Áreas do portal: cada uma é um micro-frontend com deploy próprio. */
export const AREAS: readonly Area[] = [
  { remote: 'account', path: '/conta', title: 'Minha Conta', role: 'customer' },
  { remote: 'partner', path: '/parceiro', title: 'Portal do Parceiro', role: 'partner' },
];

export const areasFor = (roles: readonly Role[]): Area[] =>
  AREAS.filter((area) => roles.includes(area.role));
