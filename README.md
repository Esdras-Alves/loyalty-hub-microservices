# Loyalty Hub

Plataforma de **programa de fidelidade** orientada a eventos: parceiros registram compras, clientes acumulam pontos e os trocam por recompensas. Os pontos expiram com o tempo.

Projeto de portfólio com o foco que sistemas de fidelidade reais exigem: **microsserviços Java/Spring Boot**, **mensageria assíncrona com RabbitMQ**, **MongoDB**, **segurança com Keycloak (OAuth2/JWT)**, **API Gateway**, **BFF em NestJS**, **micro-frontends em React** e **confiabilidade**. Isso inclui não perder nem duplicar pontos quando algo falha.

> **Status:** fases 1 (back-end orientado a eventos), 2 (segurança, gateway e BFF) e 3 (micro-frontends) concluídas. Próxima fase no [roadmap](#roadmap).

## Arquitetura

```mermaid
flowchart LR
    subgraph Web["Micro-frontends (React)"]
        Shell[shell<br/>login, rotas, isolamento]
        Shell -. Module Federation .-> Account[account<br/>Minha Conta]
        Shell -. Module Federation .-> PartnerUI[partner<br/>Portal do Parceiro]
    end
    Web -- JWT --> GW
    Partner([Integração do parceiro]) -- JWT client credentials --> GW
    KC[Keycloak<br/>OAuth2 / OIDC] -. emite tokens .-> Web
    KC -. emite tokens .-> Partner

    GW[api-gateway<br/>Spring Cloud Gateway] -- /bff/** --> BFF[bff<br/>NestJS]
    GW -- /api/** --> Accrual
    GW -- /api/** --> Ledger
    GW -- /api/** --> Rewards
    GW -- /api/** --> Notification
    BFF -- token relay --> Accrual
    BFF -- token relay --> Ledger
    BFF -- token relay --> Rewards
    BFF -- token relay --> Notification

    subgraph Microsserviços
        Accrual[accrual-service<br/>regras e compras]
        Ledger[ledger-service<br/>saldo, extrato, expiração]
        Rewards[rewards-service<br/>catálogo e resgates]
        Notification[notification-service<br/>mensagens ao cliente]
    end

    Accrual -- purchase.registered --> MQ{{RabbitMQ<br/>loyalty.events}}
    MQ -- purchase.registered --> Ledger
    Rewards -- redemption.requested --> MQ
    MQ -- redemption.requested --> Ledger
    Ledger -- points.debited / points.debit-rejected --> MQ
    MQ -- points.debited / points.debit-rejected --> Rewards
    Ledger -- points.credited / points.expired --> MQ
    Rewards -- redemption.confirmed / rejected --> MQ
    MQ -- points.* / redemption.* --> Notification
```

| Componente | Porta | Responsabilidade |
|---|---|---|
| `api-gateway` | 8080 | **Porta de entrada única**: roteamento, validação de JWT, CORS, circuit breaker (Resilience4j), retry e correlation id |
| `bff` | 3000 | **Backend for Frontend (NestJS)**: agrega os serviços em respostas prontas para cada tela, com degradação parcial |
| `web-shell` | 5180 | **Portal**: login (Authorization Code + PKCE), navegação por papel e carregamento dos micro-frontends |
| `web-account` | 5181 | Micro-frontend "Minha Conta": saldo, extrato, recompensas e resgates |
| `web-partner` | 5182 | Micro-frontend "Portal do Parceiro": regra de acúmulo e registro de compras |
| `keycloak` | 8180 | Identidade: realm `loyalty`, papéis `customer`, `partner` e `admin` |
| `accrual-service` | 8081 | Regras por parceiro, registro idempotente de compras e cálculo de pontos |
| `ledger-service` | 8082 | Conta e extrato do cliente, crédito, débito FIFO por vencimento, expiração agendada |
| `rewards-service` | 8083 | Catálogo, reserva atômica de estoque e o saga de resgate |
| `notification-service` | 8084 | Notificações ao cliente a partir dos eventos |
| `loyalty-commons` | — | Contratos de eventos, outbox, idempotência, segurança, tratamento de erros e correlation id |

Cada microsserviço tem **seu próprio banco** (database-per-service) e só se comunica com os outros por eventos.

### Saga de resgate (coreografado)

```mermaid
sequenceDiagram
    participant C as Cliente
    participant R as rewards-service
    participant L as ledger-service
    participant N as notification-service

    C->>R: POST /redemptions
    R->>R: reserva estoque ($inc atômico) + Redemption PENDING
    R-->>C: 202 Accepted (PENDING)
    R->>L: RedemptionRequested
    alt saldo suficiente
        L->>L: debita lotes que vencem primeiro (FIFO)
        L->>R: PointsDebited
        R->>R: CONFIRMED
        R->>N: RedemptionConfirmed
    else saldo insuficiente
        L->>R: PointsDebitRejected
        R->>R: REJECTED + devolve estoque (compensação)
        R->>N: RedemptionRejected
    end
```

## Segurança

| Camada | O que valida |
|---|---|
| **Keycloak** | Emite os tokens. Clientes e admin usam o client público `loyalty-web` (Authorization Code + PKCE). Parceiros usam *client credentials*, com o claim `partner_id` no token. |
| **api-gateway** | Rejeita requisições sem token válido antes de chegarem à rede interna. Só o catálogo é público. |
| **bff** | Valida o JWT de novo (assinatura via JWKS e emissor) e verifica papéis com `@Roles`. O cliente **nunca informa o próprio id**: ele sai do token. |
| **Microsserviços** | Cada um é um *OAuth2 Resource Server* (defesa em profundidade). Regras de dono do recurso ficam em `@PreAuthorize`, por exemplo `@access.isSelfOrAdmin(#customerId)`. Um parceiro só registra compras com o próprio `partner_id`. |

| Usuário de demonstração | Senha | Papel |
|---|---|---|
| `ana` | `ana123` | customer |
| `bia` | `bia123` | customer |
| `carla` | `carla123` | partner, pelo portal (grupo `sky-airlines`, que define o `partner_id`) |
| `admin` | `admin123` | admin (suporte: vê qualquer cliente, cadastra recompensas) |
| client `partner-sky-airlines` | secret `sky-airlines-dev-secret` | partner (`partner_id=sky-airlines`) |

> Credenciais apenas para ambiente local. O *password grant* do `loyalty-web` está habilitado só para facilitar a demonstração por linha de comando.

## BFF (NestJS)

O BFF expõe o que as telas precisam, sem que o front-end conheça a topologia dos serviços:

| Endpoint | Papel | O que faz |
|---|---|---|
| `GET /bff/me/dashboard` | customer | Saldo, extrato, resgates e notificações em **4 chamadas paralelas**. Se um serviço cair, a tela vem com a seção em `degraded` em vez de falhar inteira. |
| `GET /bff/catalog` | público | Vitrine. Para cliente logado, indica `affordable` e `missingPoints` por recompensa. |
| `POST /bff/redemptions` | customer | Resgate com o cliente do token. |
| `GET /bff/redemptions[/:id]` | customer | Acompanhamento dos resgates. |
| `GET /bff/partner/rule` | partner | Regra de acúmulo do próprio parceiro. |
| `POST /bff/partner/purchases` | partner | Registro de compra com o `partner_id` do token. |

Erros de negócio dos serviços (por exemplo `422 OUT_OF_STOCK`) chegam ao front com o Problem Details original. Falhas de infraestrutura viram `503` sem vazar detalhes internos.

## Micro-frontends (React)

O código fica em [`frontends/`](frontends), um workspace npm com três aplicações e um pacote compartilhado:

| Pasta | Papel |
|---|---|
| `apps/shell` | Host: autenticação, layout e rotas. Não conhece as telas dos outros. |
| `apps/account`, `apps/partner` | Remotos: cada um expõe `./App` e tem **build, imagem e deploy próprios**. |
| `packages/shared` | Contrato entre shell e remotos, cliente HTTP, formatação e estilos base. |

- **Contrato explícito:** o remoto recebe só `session`, `apiUrl` e `basePath` ([`contract.ts`](frontends/packages/shared/src/contract.ts)). Ele não sabe que existe um Keycloak. O ESLint impede que um micro-frontend importe código de outro.
- **Falha isolada:** com um remoto fora do ar, o shell mostra o aviso só naquela área, e "Tentar de novo" recupera sem recarregar a página.
- **Uma imagem para todos os ambientes:** as URLs dos remotos, da API e do Keycloak vêm do `/config.json`, gerado pelo nginx a partir de variáveis do container.
- **Cada time roda sozinho:** os remotos também abrem isolados (portas 5181 e 5182), com o próprio login.
- **Resgate assíncrono na tela:** a API responde `PENDING`, e a interface acompanha até `CONFIRMED` ou `REJECTED`.
- **Suporte:** toda mensagem de erro da API traz o correlation id, o mesmo que aparece nos logs do back-end.

## Decisões técnicas

| Problema | Solução |
|---|---|
| Gravar no banco e publicar no broker não é atômico: uma falha entre os dois perde ou duplica eventos | **Transactional Outbox**: o evento é gravado na *mesma transação MongoDB* da mudança de negócio. Um relay publica no RabbitMQ e aguarda o *publisher confirm* ([`OutboxRelay`](loyalty-commons/src/main/java/com/loyaltyhub/commons/outbox/OutboxRelay.java)). |
| O RabbitMQ entrega *at-least-once*, então o mesmo evento pode chegar duas vezes | **Idempotent Consumer**: o `eventId` é registrado em `processed_events` na mesma transação ([`IdempotencyGuard`](loyalty-commons/src/main/java/com/loyaltyhub/commons/inbox/IdempotencyGuard.java)). Índices únicos no ledger servem de segunda barreira. |
| O parceiro reenvia a mesma compra após um timeout | `POST /purchases` é **idempotente** por `(partnerId, externalId)`: responde 201 na primeira vez e 200 nas seguintes. |
| Mensagem com erro ("poison message") travando a fila | **Retry com backoff exponencial** (3 tentativas) e depois **dead-letter queue** `<fila>.dlq` para análise. |
| Duas atualizações concorrentes no mesmo saldo | **Lock otimista** (`@Version`) na conta. O conflito é reprocessado pelo retry do listener. |
| Vender a mesma unidade do estoque duas vezes | `findAndModify` com `stock > 0` e `$inc: -1`, **atômico** no MongoDB. |
| Cliente perdendo pontos por expiração | Débito consome **primeiro os lotes que vencem antes** ([`PointsAllocator`](ledger-service/src/main/java/com/loyaltyhub/ledger/entry/PointsAllocator.java)). |
| Um serviço lento derrubando o resto | **Circuit breaker e time limiter** no gateway (Resilience4j), com fallback `503` em Problem Details. No BFF, timeout por chamada e **degradação parcial** da tela. |
| Cliente acessando dados de outro cliente | O id do cliente vem do JWT. Os serviços aplicam `@PreAuthorize` com regras de dono do recurso ([`AccessPolicy`](loyalty-commons/src/main/java/com/loyaltyhub/commons/security/AccessPolicy.java)). |
| `iss` do token diferente entre o navegador e a rede Docker | O Keycloak publica sempre a URL pública (`KC_HOSTNAME`). Os serviços buscam as chaves pela rede interna (`jwk-set-uri`) e validam o emissor público (`issuer-uri`). |
| React ou roteador duplicado quebrando hooks entre shell e remotos | `react`, `react-dom` e `react-router` são **singletons** do Module Federation, com a mesma configuração em todos os apps ([`vite.shared.ts`](frontends/vite.shared.ts)). |
| Navegador usando um remoto antigo depois do deploy | `remoteEntry.js` é sempre revalidado (`no-cache`). Os demais arquivos têm hash no nome e cache permanente. |
| Token vencido no meio do uso | O cliente HTTP renova o token e repete a chamada **uma vez**, com o mesmo correlation id. Se falhar, volta ao login. |
| Rastrear uma jornada entre vários serviços em produção | **Correlation id** gerado no gateway e propagado para BFF, MDC, outbox, header AMQP e consumidores. Aparece em todas as linhas de log. |
| Erros de API inconsistentes | **Problem Details (RFC 9457)** com `code` estável para o front-end. |

## Stack

- **Java 21**, **Spring Boot 3.5** (Web, Data MongoDB, AMQP, Security, OAuth2 Resource Server, Validation, Actuator)
- **Spring Cloud Gateway** + **Resilience4j**
- **Node.js 24**, **NestJS 11**, **TypeScript**, class-validator
- **React 19**, **TypeScript**, **Vite 7**, **Module Federation 2**, React Router 7, TanStack Query, oidc-client-ts e **nginx**
- **Keycloak 26** (OAuth2 / OpenID Connect, JWT)
- **MongoDB 7** (replica set para transações multi-documento)
- **RabbitMQ 3.13** (topic exchange, DLX/DLQ, publisher confirms)
- **springdoc-openapi** (Swagger UI com botão *Authorize* em cada serviço)
- Testes: **JUnit 5, Mockito, AssertJ, Spring Security Test, Testcontainers, Awaitility, JaCoCo, Jest, Supertest, React Testing Library**
- Qualidade no BFF e no front: **ESLint** (typescript-eslint, regras com tipos, acessibilidade com jsx-a11y) e **Prettier**
- **Docker** (imagens multi-stage, usuário não-root) e **Docker Compose**

## Como rodar

Pré-requisito: **Docker**. Para desenvolver, **Java 21** e **Node.js 24**.

```bash
# Sobe infraestrutura, Keycloak, gateway, BFF, os 4 microsserviços e os 3 micro-frontends
docker compose up --build -d

# Acompanhe até todos ficarem "healthy"
docker compose ps
```

| O quê | Onde |
|---|---|
| **Portal (entre com `ana` ou `carla`)** | http://localhost:5180 |
| **API Gateway (entrada única)** | http://localhost:8080 |
| Keycloak (console admin: `admin` / `admin`) | http://localhost:8180 |
| Swagger de cada serviço | http://localhost:8081/swagger-ui.html (8082, 8083, 8084) |
| RabbitMQ Management (`loyalty` / `loyalty`) | http://localhost:15672 |

> O ambiente completo usa cerca de 3 GB de memória do Docker. Com pouca memória, construa as imagens uma por vez: `docker compose build <serviço>`.

Para demonstrar pelo portal: entre como `carla`, registre uma compra para o cliente `ana`, saia, entre como `ana` e resgate uma recompensa.

### Desenvolvendo o front-end

```bash
docker compose stop web-shell web-account web-partner  # libera as portas 5180 a 5182
cd frontends && npm install && npm run dev             # os três apps com hot reload
```

### Obtendo um token

```bash
# Cliente (Ana)
TOKEN=$(curl -s localhost:8180/realms/loyalty/protocol/openid-connect/token \
  -d grant_type=password -d client_id=loyalty-web -d username=ana -d password=ana123 | jq -r .access_token)

# Parceiro (Sky Airlines, client credentials)
PARTNER=$(curl -s localhost:8180/realms/loyalty/protocol/openid-connect/token \
  -d grant_type=client_credentials -d client_id=partner-sky-airlines \
  -d client_secret=sky-airlines-dev-secret | jq -r .access_token)
```

No PowerShell:

```powershell
$TOKEN = (Invoke-RestMethod -Method Post http://localhost:8180/realms/loyalty/protocol/openid-connect/token -Body @{grant_type='password'; client_id='loyalty-web'; username='ana'; password='ana123'}).access_token
```

### Roteiro de demonstração

O arquivo [`docs/requests.http`](docs/requests.http) tem o roteiro completo (VS Code + extensão REST Client), com o login já encadeado. Resumo:

```bash
# 1. A Sky Airlines registra uma compra de R$ 1.500 para a Ana (2 pontos por real = 3.000 pontos)
curl -X POST localhost:8080/bff/partner/purchases -H "Authorization: Bearer $PARTNER" -H 'Content-Type: application/json' \
  -d '{"externalId":"order-1001","customerId":"ana","amount":1500.00,"currency":"BRL"}'

# 2. Tela inicial da Ana em uma única chamada
curl localhost:8080/bff/me/dashboard -H "Authorization: Bearer $TOKEN"

# 3. Vitrine personalizada: o que ela já consegue resgatar
curl localhost:8080/bff/catalog -H "Authorization: Bearer $TOKEN"

# 4. Resgate (o id do cliente vem do token)
curl -X POST localhost:8080/bff/redemptions -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"rewardId":"<id do catálogo>"}'

# 5. A Ana tentando ver o saldo da Bia: 403
curl -i localhost:8080/api/v1/accounts/bia -H "Authorization: Bearer $TOKEN"
```

## Testes

```bash
./mvnw verify                          # Java: unitários, segurança e integração
cd bff && npm test && npm run test:e2e  # BFF: Jest e Supertest
cd bff && npm run lint                  # ESLint + Prettier
cd frontends && npm test                # Micro-frontends: Jest + React Testing Library
cd frontends && npm run lint && npm run typecheck
```

- **Java, unitários** (sempre rodam): cálculo de pontos, alocação FIFO, máquina de estados do resgate, outbox, regras de acesso (`AccessPolicy`) e controllers com `@WebMvcTest` cobrindo **401/403** por papel e dono do recurso.
- **Gateway**: roteamento, token obrigatório, catálogo público, repasse do `Authorization` e do correlation id, **fallback 503** com serviço fora do ar e preflight de **CORS**.
- **Java, integração com Testcontainers** (`*IntegrationTest`): MongoDB e RabbitMQ reais validando os fluxos completos. **São ignorados automaticamente se o Docker não estiver rodando.**
- **BFF, Jest**: agregação com degradação parcial, vitrine personalizada, cliente HTTP (token relay, timeout, erros) e **verificação real de JWT** com chaves RSA e JWKS gerados no próprio teste: assinatura forjada, emissor errado e token expirado são recusados.
- **BFF, Supertest (e2e)**: a aplicação Nest completa com autenticação, papéis, validação de payload e tradução de erros (422 repassado, 503 sem vazar detalhes).
- **Micro-frontends, React Testing Library**: login e áreas por papel, isolamento de remoto fora do ar ou com erro de render, saga de resgate na tela, seções degradadas, formulário do parceiro, renovação de token e retorno seguro do login.
- Cobertura: JaCoCo em `*/target/site/jacoco/index.html` e `npm run test:cov` no BFF e no front (mínimo de 80% das linhas no front).

## Runbook de sustentação

| Sintoma | Onde olhar | Ação |
|---|---|---|
| Cliente diz que não recebeu pontos | `GET /purchases?customerId=` no accrual. Depois a coleção `outbox` do accrual (`status`, `lastError`) | Se o outbox estiver `FAILED`, corrigir a causa e voltar o `status` para `PENDING`: o relay republica e o ledger ignora duplicatas. |
| Mensagens acumulando em `*.dlq` | RabbitMQ Management → fila `.dlq` → *Get messages* (header `x-death` mostra o motivo) | Corrigir a causa e mover as mensagens de volta para a fila original (*Move messages*/shovel). O processamento é idempotente. |
| Resgate preso em `PENDING` | Buscar o `redemptionId` nos logs e seguir o `correlationId` por todos os serviços | Verificar `ledger.redemption-requested(.dlq)` e o outbox do ledger. |
| Saldo divergente do extrato | Invariante: `accounts.balance == soma(remainingPoints)` dos créditos do cliente | Todo lançamento tem `sourceId` rastreável até a compra, o resgate ou o lote expirado. |
| Pico de 409 Conflict | Lock otimista: várias operações simultâneas no mesmo cliente | É esperado e seguro: o cliente HTTP deve tentar de novo. Os listeners reprocessam sozinhos. |
| Muitos `401` após deploy | `iss` do token × `OAUTH2_ISSUER_URI` dos serviços; relógio dos servidores | O `iss` precisa ser exatamente a URL pública do Keycloak (`KC_HOSTNAME`). |
| `503 Serviço indisponível` no gateway | Actuator `/actuator/health` do serviço e estado do circuit breaker (`/actuator/metrics`) | O circuito fecha sozinho quando o serviço volta (meia-abertura após 15 s). |
| "Minha Conta está fora do ar" no portal | `http://localhost:5181/remoteEntry.js` e o container `web-account` (ou `web-partner`, na 5182) | Subir o container e clicar em "Tentar de novo". O resto do portal não é afetado. |
| Dashboard com `degraded` preenchido | Logs do BFF com o mesmo `correlationId` | Mostra qual serviço falhou. O restante da tela continua funcional. |

## Roadmap

- [x] **Fase 1:** microsserviços, RabbitMQ (outbox, idempotência, DLQ), MongoDB, Docker Compose e testes
- [x] **Fase 2:** Keycloak (OAuth2/JWT, papéis de cliente, parceiro e admin), Spring Cloud Gateway e BFF em **NestJS + TypeScript** (Jest + Supertest, ESLint + Prettier)
- [x] **Fase 3:** **micro-frontends React + TypeScript** (Module Federation): shell, "Minha Conta" e "Portal do Parceiro" (Jest + React Testing Library)
- [ ] **Fase 4:** Kubernetes com **Helm**, CI (GitHub Actions + `.gitlab-ci.yml`), SonarQube, gitleaks, Husky e observabilidade com OpenTelemetry
