import { INestApplication, UnauthorizedException } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import request from 'supertest';
import type { App } from 'supertest/types';
import { AppModule } from '../src/app.module';
import type { AuthenticatedUser } from '../src/auth/authenticated-user';
import { JwtVerifier } from '../src/auth/jwt-verifier';
import { DownstreamError } from '../src/clients/downstream.error';
import { LoyaltyApiClient } from '../src/clients/loyalty-api.client';
import { configureApp } from '../src/setup';

/** Tokens "fake": cada string representa um usuário do realm. */
const USERS: Record<string, Omit<AuthenticatedUser, 'token'>> = {
  'token-ana': { username: 'ana', roles: ['customer'] },
  'token-sky': {
    username: 'service-account-partner-sky-airlines',
    roles: ['partner'],
    partnerId: 'sky-airlines',
  },
};

const fakeVerifier = {
  verify: (token: string): Promise<AuthenticatedUser> => {
    const user = USERS[token];
    return user ? Promise.resolve({ ...user, token }) : Promise.reject(new UnauthorizedException());
  },
};

describe('BFF (e2e)', () => {
  let app: INestApplication<App>;
  const api = {
    getAccount: jest.fn(),
    getEntries: jest.fn(),
    listRedemptions: jest.fn(),
    listNotifications: jest.fn(),
    listRewards: jest.fn(),
    requestRedemption: jest.fn(),
    getRedemption: jest.fn(),
    registerPurchase: jest.fn(),
    getPartnerRule: jest.fn(),
  };

  beforeAll(async () => {
    const moduleRef = await Test.createTestingModule({ imports: [AppModule] })
      .overrideProvider(JwtVerifier)
      .useValue(fakeVerifier)
      .overrideProvider(LoyaltyApiClient)
      .useValue(api)
      .compile();
    app = configureApp(moduleRef.createNestApplication());
    await app.init();
  });

  afterAll(() => app.close());

  beforeEach(() => {
    jest.resetAllMocks();
    const emptyPage = { content: [], page: 0, size: 5, totalElements: 0, totalPages: 0 };
    api.getAccount.mockResolvedValue({
      customerId: 'ana',
      balance: 3000,
      pointsExpiringIn30Days: 0,
      nextExpiration: null,
    });
    api.getEntries.mockResolvedValue(emptyPage);
    api.listRedemptions.mockResolvedValue(emptyPage);
    api.listNotifications.mockResolvedValue(emptyPage);
    api.listRewards.mockResolvedValue([
      {
        id: 'r1',
        sku: 'CAFE',
        name: 'Café',
        description: null,
        pointsCost: 150,
        stock: 3,
        imageUrl: null,
        active: true,
      },
    ]);
  });

  it('GET /bff/health é público', () =>
    request(app.getHttpServer()).get('/bff/health').expect(200, { status: 'UP' }));

  describe('dashboard', () => {
    it('exige token', () => request(app.getHttpServer()).get('/bff/me/dashboard').expect(401));

    it('rejeita token inválido', () =>
      request(app.getHttpServer())
        .get('/bff/me/dashboard')
        .auth('forjado', { type: 'bearer' })
        .expect(401));

    it('parceiro não acessa a área do cliente', () =>
      request(app.getHttpServer())
        .get('/bff/me/dashboard')
        .auth('token-sky', { type: 'bearer' })
        .expect(403));

    it('agrega os dados do cliente e propaga o correlation id', async () => {
      const response = await request(app.getHttpServer())
        .get('/bff/me/dashboard')
        .auth('token-ana', { type: 'bearer' })
        .set('X-Correlation-Id', 'trace-123')
        .expect(200);

      expect(response.headers['x-correlation-id']).toBe('trace-123');
      expect(response.body).toMatchObject({
        customerId: 'ana',
        balance: { points: 3000 },
        degraded: [],
      });
      expect(api.getAccount).toHaveBeenCalledWith(
        { token: 'token-ana', correlationId: 'trace-123' },
        'ana',
      );
    });
  });

  describe('catálogo', () => {
    it('é público para visitantes', async () => {
      const response = await request(app.getHttpServer()).get('/bff/catalog').expect(200);
      expect(response.body.items[0]).toMatchObject({ name: 'Café', affordable: null });
    });

    it('é personalizado para o cliente logado', async () => {
      const response = await request(app.getHttpServer())
        .get('/bff/catalog')
        .auth('token-ana', { type: 'bearer' })
        .expect(200);
      expect(response.body).toMatchObject({
        balance: 3000,
        items: [{ affordable: true, missingPoints: 0 }],
      });
    });
  });

  describe('resgates', () => {
    it('usa o cliente do token, nunca o do corpo', async () => {
      api.requestRedemption.mockResolvedValue({ id: 'red-1', status: 'PENDING' });

      await request(app.getHttpServer())
        .post('/bff/redemptions')
        .auth('token-ana', { type: 'bearer' })
        .send({ rewardId: 'r1' })
        .expect(202, { id: 'red-1', status: 'PENDING' });

      expect(api.requestRedemption).toHaveBeenCalledWith(
        expect.objectContaining({ token: 'token-ana' }),
        'ana',
        'r1',
      );
    });

    it('recusa campos não permitidos no corpo', () =>
      request(app.getHttpServer())
        .post('/bff/redemptions')
        .auth('token-ana', { type: 'bearer' })
        .send({ rewardId: 'r1', customerId: 'bia' })
        .expect(400));

    it('repassa o erro de negócio do serviço (422 OUT_OF_STOCK)', async () => {
      api.requestRedemption.mockRejectedValue(
        new DownstreamError('rewards', 422, {
          title: 'Regra de negócio violada',
          code: 'OUT_OF_STOCK',
        }),
      );

      const response = await request(app.getHttpServer())
        .post('/bff/redemptions')
        .auth('token-ana', { type: 'bearer' })
        .send({ rewardId: 'r1' })
        .expect(422);
      expect(response.body.code).toBe('OUT_OF_STOCK');
    });

    it('serviço fora do ar vira 503 sem vazar detalhes', async () => {
      api.requestRedemption.mockRejectedValue(
        new DownstreamError('rewards', 0, undefined, 'ECONNREFUSED 10.0.0.7'),
      );

      const response = await request(app.getHttpServer())
        .post('/bff/redemptions')
        .auth('token-ana', { type: 'bearer' })
        .send({ rewardId: 'r1' })
        .expect(503);
      expect(response.body).toMatchObject({ title: 'Serviço indisponível', service: 'rewards' });
      expect(JSON.stringify(response.body)).not.toContain('10.0.0.7');
    });
  });

  describe('portal do parceiro', () => {
    it('registra a compra com o partner_id do token', async () => {
      api.registerPurchase.mockResolvedValue({ id: 'p-1', points: 300 });

      await request(app.getHttpServer())
        .post('/bff/partner/purchases')
        .auth('token-sky', { type: 'bearer' })
        .send({ externalId: 'order-9', customerId: 'ana', amount: 150, currency: 'BRL' })
        .expect(201);

      expect(api.registerPurchase).toHaveBeenCalledWith(
        expect.anything(),
        expect.objectContaining({ partnerId: 'sky-airlines', customerId: 'ana' }),
      );
    });

    it('cliente não registra compras', () =>
      request(app.getHttpServer())
        .post('/bff/partner/purchases')
        .auth('token-ana', { type: 'bearer' })
        .send({ externalId: 'order-9', customerId: 'ana', amount: 150, currency: 'BRL' })
        .expect(403));

    it('valida o payload', () =>
      request(app.getHttpServer())
        .post('/bff/partner/purchases')
        .auth('token-sky', { type: 'bearer' })
        .send({ externalId: '', customerId: 'ana', amount: -5, currency: 'reais' })
        .expect(400));
  });
});
