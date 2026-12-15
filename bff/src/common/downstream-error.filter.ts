import { ArgumentsHost, Catch, ExceptionFilter, HttpStatus, Logger } from '@nestjs/common';
import type { Response } from 'express';
import { DownstreamError } from '../clients/downstream.error';

/** Erros de negócio repassados ao front-end sem alteração (ex.: 422 OUT_OF_STOCK). */
const PASS_THROUGH = new Set([400, 401, 403, 404, 409, 422]);

/**
 * Traduz falhas dos microsserviços: erros de cliente (4xx) passam adiante com o Problem Details
 * original; falhas de infraestrutura viram 503, sem vazar detalhes internos.
 */
@Catch(DownstreamError)
export class DownstreamErrorFilter implements ExceptionFilter {
  private readonly logger = new Logger(DownstreamErrorFilter.name);

  catch(error: DownstreamError, host: ArgumentsHost): void {
    const response = host.switchToHttp().getResponse<Response>();

    if (PASS_THROUGH.has(error.status)) {
      response
        .status(error.status)
        .type('application/problem+json')
        .send(error.body ?? {});
      return;
    }

    this.logger.error(`${error.service}: ${error.message}`);
    response
      .status(HttpStatus.SERVICE_UNAVAILABLE)
      .type('application/problem+json')
      .send({
        type: 'https://loyaltyhub.dev/problems/service-unavailable',
        title: 'Serviço indisponível',
        status: HttpStatus.SERVICE_UNAVAILABLE,
        detail: `O serviço '${error.service}' está temporariamente indisponível. Tente novamente em instantes.`,
        service: error.service,
      });
  }
}
