import { UnauthorizedException } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import jwt from 'jsonwebtoken';
import { generateKeyPairSync, KeyObject } from 'node:crypto';
import { createServer, Server } from 'node:http';
import { AddressInfo } from 'node:net';
import { JwtVerifier, toAuthenticatedUser } from './jwt-verifier';

const ISSUER = 'http://keycloak.test/realms/loyalty';

/** JWKS real servido por um HTTP local: exercita o mesmo caminho usado com o Keycloak. */
describe('JwtVerifier', () => {
  const realmKey = generateKeyPairSync('rsa', { modulusLength: 2048 });
  const attackerKey = generateKeyPairSync('rsa', { modulusLength: 2048 });
  let server: Server;
  let verifier: JwtVerifier;

  beforeAll(async () => {
    const jwk = {
      ...(realmKey.publicKey.export({ format: 'jwk' }) as object),
      kid: 'k1',
      alg: 'RS256',
      use: 'sig',
    };
    server = createServer((_req, res) => {
      res.setHeader('Content-Type', 'application/json');
      res.end(JSON.stringify({ keys: [jwk] }));
    });
    await new Promise<void>((resolve) => server.listen(0, resolve));
    const { port } = server.address() as AddressInfo;
    const config = {
      get: () => ({ issuer: ISSUER, jwksUri: `http://localhost:${port}/certs` }),
    } as unknown as ConfigService;
    verifier = new JwtVerifier(config as never);
  });

  afterAll(() => new Promise<void>((resolve) => server.close(() => resolve())));

  const sign = (key: KeyObject, claims: object, options: jwt.SignOptions = {}) =>
    jwt.sign(claims, key, {
      algorithm: 'RS256',
      keyid: 'k1',
      issuer: ISSUER,
      expiresIn: 60,
      ...options,
    });

  it('aceita token válido do realm e extrai usuário e papéis', async () => {
    const token = sign(realmKey.privateKey, {
      sub: 'uuid-ana',
      preferred_username: 'ana',
      realm_access: { roles: ['customer', 'offline_access'] },
    });

    const user = await verifier.verify(token);

    expect(user).toEqual({
      username: 'ana',
      roles: ['customer', 'offline_access'],
      partnerId: undefined,
      token,
    });
  });

  it('rejeita token assinado por outra chave', async () => {
    const forged = sign(attackerKey.privateKey, {
      preferred_username: 'admin',
      realm_access: { roles: ['admin'] },
    });
    await expect(verifier.verify(forged)).rejects.toBeInstanceOf(UnauthorizedException);
  });

  it('rejeita token de outro emissor', async () => {
    const token = sign(
      realmKey.privateKey,
      { preferred_username: 'ana' },
      { issuer: 'http://evil.test' },
    );
    await expect(verifier.verify(token)).rejects.toBeInstanceOf(UnauthorizedException);
  });

  it('rejeita token expirado', async () => {
    const token = sign(realmKey.privateKey, { preferred_username: 'ana' }, { expiresIn: -10 });
    await expect(verifier.verify(token)).rejects.toBeInstanceOf(UnauthorizedException);
  });

  it('rejeita texto que não é JWT', async () => {
    await expect(verifier.verify('not-a-jwt')).rejects.toBeInstanceOf(UnauthorizedException);
  });

  it('lê partner_id e usa sub quando não há preferred_username', () => {
    const user = toAuthenticatedUser(
      { sub: 'svc', partner_id: 'sky-airlines', realm_access: { roles: ['partner'] } },
      't',
    );
    expect(user).toMatchObject({ username: 'svc', partnerId: 'sky-airlines', roles: ['partner'] });
  });
});
