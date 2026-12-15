import { randomUUID } from 'node:crypto';
import type { NextFunction, Response } from 'express';
import type { LoyaltyRequest } from '../auth/authenticated-user';

export const CORRELATION_HEADER = 'x-correlation-id';

/** Reaproveita o correlation id vindo do gateway (ou gera um) e o devolve na resposta. */
export function correlationIdMiddleware(
  req: LoyaltyRequest,
  res: Response,
  next: NextFunction,
): void {
  const incoming = req.header(CORRELATION_HEADER);
  const correlationId = incoming && incoming.length <= 100 ? incoming : randomUUID();
  req.correlationId = correlationId;
  res.setHeader('X-Correlation-Id', correlationId);
  next();
}
