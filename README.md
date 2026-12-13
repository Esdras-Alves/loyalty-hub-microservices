# Loyalty Hub

Plataforma de **programa de fidelidade** orientada a eventos: parceiros registram compras, clientes acumulam pontos e os trocam por recompensas. Os pontos expiram com o tempo.

Projeto de portfólio com o foco que sistemas de fidelidade reais exigem: **microsserviços Java/Spring Boot**, **mensageria assíncrona com RabbitMQ**, **MongoDB** e **confiabilidade**. Isso inclui não perder nem duplicar pontos quando algo falha.

> **Status:** fase 1 (back-end) concluída. Próximas fases no [roadmap](#roadmap).

## Arquitetura

```mermaid
flowchart LR
    Partner([Parceiro]) -- POST /purchases --> Accrual
    Customer([Cliente]) -- POST /redemptions --> Rewards

    subgraph Serviços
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

    Accrual --- M1[(MongoDB)]
    Ledger --- M2[(MongoDB)]
    Rewards --- M3[(MongoDB)]
    Notification --- M4[(MongoDB)]
```

| Serviço | Porta | Responsabilidade |
|---|---|---|
| `accrual-service` | 8081 | Regras por parceiro, registro idempotente de compras e cálculo de pontos |
| `ledger-service` | 8082 | Conta e extrato do cliente, crédito, débito FIFO por vencimento, expiração agendada |
| `rewards-service` | 8083 | Catálogo, reserva atômica de estoque e o saga de resgate |
| `notification-service` | 8084 | Notificações ao cliente a partir dos eventos |
| `loyalty-commons` | — | Contratos de eventos, outbox, idempotência, tratamento de erros e correlation id |

Cada serviço tem **seu próprio banco** (database-per-service) e só se comunica com os outros por eventos.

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
| Rastrear uma jornada entre 4 serviços em produção | **Correlation id** propagado de HTTP → MDC → outbox → header AMQP → consumidor. Aparece em todas as linhas de log. |
| Erros de API inconsistentes | **Problem Details (RFC 9457)** com `code` estável para o front-end. |

## Stack

- **Java 21**, **Spring Boot 3.5** (Web, Data MongoDB, AMQP, Validation, Actuator)
- **MongoDB 7** (replica set para transações multi-documento)
- **RabbitMQ 3.13** (topic exchange, DLX/DLQ, publisher confirms)
- **springdoc-openapi** (Swagger UI em cada serviço)
- **JUnit 5, Mockito, AssertJ, Testcontainers, Awaitility, JaCoCo**
- **Docker** (imagem multi-stage, usuário não-root) e **Docker Compose**

## Como rodar

Pré-requisitos: **Docker** para subir tudo, ou **Java 21** + Docker para rodar os serviços pela IDE.

```bash
# Sobe MongoDB, RabbitMQ e os 4 serviços
docker compose up --build -d

# Acompanhe até todos ficarem "healthy"
docker compose ps
```

| O quê | Onde |
|---|---|
| Swagger do accrual | http://localhost:8081/swagger-ui.html |
| Swagger do ledger | http://localhost:8082/swagger-ui.html |
| Swagger do rewards | http://localhost:8083/swagger-ui.html |
| Swagger do notification | http://localhost:8084/swagger-ui.html |
| RabbitMQ Management | http://localhost:15672 (usuário e senha `loyalty`) |

Para rodar um serviço pela IDE, suba só a infraestrutura (`docker compose up -d mongo rabbitmq`) e execute a classe `*Application`.

### Roteiro de demonstração

O arquivo [`docs/requests.http`](docs/requests.http) tem todas as chamadas e pode ser executado no IntelliJ ou no VS Code (extensão REST Client). Resumo:

```bash
# 1. Ana compra R$ 1.500 na Sky Airlines (2 pontos por real) e ganha 3.000 pontos
curl -X POST localhost:8081/api/v1/purchases -H 'Content-Type: application/json' \
  -d '{"partnerId":"sky-airlines","externalId":"order-1001","customerId":"ana","amount":1500.00,"currency":"BRL"}'

# 2. Saldo e extrato
curl localhost:8082/api/v1/accounts/ana
curl localhost:8082/api/v1/accounts/ana/entries

# 3. Resgata uma recompensa (pegue o id em GET localhost:8083/api/v1/rewards)
curl -X POST localhost:8083/api/v1/redemptions -H 'Content-Type: application/json' \
  -d '{"customerId":"ana","rewardId":"<id>"}'

# 4. Notificações recebidas
curl 'localhost:8084/api/v1/notifications?customerId=ana'
```

## Testes

```bash
./mvnw verify
```

- **Unitários** (sempre rodam): cálculo de pontos, alocação FIFO, máquina de estados do resgate, controllers (`@WebMvcTest`), outbox e textos das notificações.
- **Integração com Testcontainers** (`*IntegrationTest`): sobem MongoDB e RabbitMQ reais e validam os fluxos completos, como compra → outbox → broker, crédito duplicado contado uma vez só, débito, rejeição, expiração e compensação de estoque. **São ignorados automaticamente se o Docker não estiver rodando.**
- Relatório de cobertura JaCoCo em `*/target/site/jacoco/index.html`.

## Runbook de sustentação

| Sintoma | Onde olhar | Ação |
|---|---|---|
| Cliente diz que não recebeu pontos | `GET /purchases?customerId=` no accrual. Depois a coleção `outbox` do accrual (`status`, `lastError`) | Se o outbox estiver `FAILED`, corrigir a causa e voltar o `status` para `PENDING`: o relay republica e o ledger ignora duplicatas. |
| Mensagens acumulando em `*.dlq` | RabbitMQ Management → fila `.dlq` → *Get messages* (header `x-death` mostra o motivo) | Corrigir a causa e mover as mensagens de volta para a fila original (*Move messages*/shovel). O processamento é idempotente. |
| Resgate preso em `PENDING` | Buscar o `redemptionId` nos logs e seguir o `correlationId` pelos 4 serviços | Verificar `ledger.redemption-requested(.dlq)` e o outbox do ledger. |
| Saldo divergente do extrato | Invariante: `accounts.balance == soma(remainingPoints)` dos créditos do cliente | Todo lançamento tem `sourceId` rastreável até a compra, o resgate ou o lote expirado. |
| Pico de 409 Conflict | Lock otimista: várias operações simultâneas no mesmo cliente | É esperado e seguro: o cliente HTTP deve tentar de novo. Os listeners reprocessam sozinhos. |

## Roadmap

- [x] **Fase 1:** microsserviços, RabbitMQ (outbox, idempotência, DLQ), MongoDB, Docker Compose e testes
- [ ] **Fase 2:** Keycloak (OAuth2/JWT, papéis de cliente, parceiro e admin), Spring Cloud Gateway e BFF em **NestJS + TypeScript** (Jest + Supertest)
- [ ] **Fase 3:** **micro-frontends React + TypeScript** (Module Federation): shell, "Minha Conta" e "Portal do Parceiro" (React Testing Library)
- [ ] **Fase 4:** Kubernetes com **Helm**, CI (GitHub Actions + `.gitlab-ci.yml`), SonarQube, gitleaks, Husky e observabilidade com OpenTelemetry
