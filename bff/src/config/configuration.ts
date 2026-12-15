export interface AppConfig {
  port: number;
  auth: {
    issuer: string;
    jwksUri: string;
  };
  services: {
    accrual: string;
    ledger: string;
    rewards: string;
    notification: string;
  };
  httpTimeoutMs: number;
}

export default (): AppConfig => ({
  port: Number(process.env.PORT ?? 3000),
  auth: {
    issuer: process.env.OAUTH2_ISSUER_URI ?? 'http://localhost:8180/realms/loyalty',
    jwksUri:
      process.env.OAUTH2_JWK_SET_URI ??
      'http://localhost:8180/realms/loyalty/protocol/openid-connect/certs',
  },
  services: {
    accrual: process.env.ACCRUAL_URL ?? 'http://localhost:8081',
    ledger: process.env.LEDGER_URL ?? 'http://localhost:8082',
    rewards: process.env.REWARDS_URL ?? 'http://localhost:8083',
    notification: process.env.NOTIFICATION_URL ?? 'http://localhost:8084',
  },
  httpTimeoutMs: Number(process.env.HTTP_TIMEOUT_MS ?? 3000),
});
