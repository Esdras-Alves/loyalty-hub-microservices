import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import type { AppConfig } from '../config/configuration';
import { DownstreamError } from './downstream.error';
import type { RequestContext } from './request-context';

export interface HttpRequestOptions {
  method?: 'GET' | 'POST' | 'PUT';
  body?: unknown;
}

/**
 * Cliente HTTP dos microsserviços: repassa o token (token relay) e o correlation id,
 * aplica timeout e converte falhas em DownstreamError.
 */
@Injectable()
export class HttpClient {
  private readonly logger = new Logger(HttpClient.name);
  private readonly timeoutMs: number;

  constructor(config: ConfigService<AppConfig, true>) {
    this.timeoutMs = config.get('httpTimeoutMs', { infer: true });
  }

  async request<T>(
    service: string,
    url: string,
    context: RequestContext,
    options: HttpRequestOptions = {},
  ): Promise<T> {
    const headers: Record<string, string> = { Accept: 'application/json' };
    if (context.token) {
      headers.Authorization = `Bearer ${context.token}`;
    }
    if (context.correlationId) {
      headers['X-Correlation-Id'] = context.correlationId;
    }
    if (options.body !== undefined) {
      headers['Content-Type'] = 'application/json';
    }

    let response: Response;
    try {
      response = await fetch(url, {
        method: options.method ?? 'GET',
        headers,
        body: options.body === undefined ? undefined : JSON.stringify(options.body),
        signal: AbortSignal.timeout(this.timeoutMs),
      });
    } catch (error) {
      const reason = error instanceof Error ? error.message : String(error);
      this.logger.warn(`[${context.correlationId ?? '-'}] ${service} indisponível: ${reason}`);
      throw new DownstreamError(service, 0, undefined, `${service} indisponível: ${reason}`);
    }

    const text = await response.text();
    const body = text ? parseJson(text) : undefined;
    if (!response.ok) {
      throw new DownstreamError(service, response.status, body);
    }
    return body as T;
  }
}

function parseJson(text: string): unknown {
  try {
    return JSON.parse(text);
  } catch {
    return text;
  }
}
