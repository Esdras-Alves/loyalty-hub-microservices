/** Falha ao chamar um microsserviço. status = 0 significa erro de rede ou timeout. */
export class DownstreamError extends Error {
  constructor(
    readonly service: string,
    readonly status: number,
    readonly body?: unknown,
    message?: string,
  ) {
    super(message ?? `Falha ao chamar ${service} (HTTP ${status})`);
    this.name = 'DownstreamError';
  }
}
