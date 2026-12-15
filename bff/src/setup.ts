import { INestApplication, ValidationPipe } from '@nestjs/common';
import { correlationIdMiddleware } from './common/correlation-id.middleware';
import { DownstreamErrorFilter } from './common/downstream-error.filter';

/** Configuração compartilhada entre main.ts e os testes e2e. */
export function configureApp(app: INestApplication): INestApplication {
  app.setGlobalPrefix('bff');
  app.use(correlationIdMiddleware);
  app.useGlobalPipes(
    new ValidationPipe({ whitelist: true, forbidNonWhitelisted: true, transform: true }),
  );
  app.useGlobalFilters(new DownstreamErrorFilter());
  app.enableShutdownHooks();
  return app;
}
