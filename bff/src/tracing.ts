/**
 * Inicializa o OpenTelemetry. É carregado com `node --require` antes da aplicação,
 * porque a instrumentação precisa interceptar http e express antes do primeiro import.
 * Sem OTEL_EXPORTER_OTLP_ENDPOINT, não faz nada.
 */
import { OTLPTraceExporter } from '@opentelemetry/exporter-trace-otlp-proto';
import { ExpressInstrumentation, ExpressLayerType } from '@opentelemetry/instrumentation-express';
import { HttpInstrumentation } from '@opentelemetry/instrumentation-http';
import { UndiciInstrumentation } from '@opentelemetry/instrumentation-undici';
import { NodeSDK } from '@opentelemetry/sdk-node';

const CORRELATION_HEADER = 'x-correlation-id';

if (process.env.OTEL_EXPORTER_OTLP_ENDPOINT) {
  const sdk = new NodeSDK({
    serviceName: process.env.OTEL_SERVICE_NAME ?? 'bff',
    traceExporter: new OTLPTraceExporter(),
    instrumentations: [
      new HttpInstrumentation({
        ignoreIncomingRequestHook: (request) => request.url?.startsWith('/bff/health') ?? false,
        startIncomingSpanHook: (request) => {
          const correlationId = request.headers[CORRELATION_HEADER];
          return typeof correlationId === 'string' ? { 'correlation.id': correlationId } : {};
        },
      }),
      new ExpressInstrumentation({ ignoreLayersType: [ExpressLayerType.MIDDLEWARE] }),
      // O fetch nativo do Node usa undici: é ele que repassa o traceparent aos microsserviços.
      new UndiciInstrumentation(),
    ],
  });
  sdk.start();

  // Envia os últimos spans antes de o pod terminar.
  process.once('SIGTERM', () => {
    void sdk.shutdown().finally(() => process.exit(0));
  });
}
