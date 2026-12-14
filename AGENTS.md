# AGENTS.md — Crateo backend

Instructions for AI coding assistants (Claude Code, GitHub Copilot, Gemini, Windsurf, Cursor, Codex) and for new developers. Read this first, then the docs it points to.

## What Crateo is
A supply chain and inventory platform for Nigerian distributors and wholesalers: products and units of measure, multi-location stock with an audited ledger, purchase orders, sales orders and invoices, payments and customer balances, low-stock alerts and reports. One backend serves a responsive web app (React) and a mobile app (React Native, Android + iOS).

## Source documents (read before designing or coding a feature)
All docs live in `../../docs/` (that is, `crateo/docs`, two levels up from this `mono-backend/` folder). The Markdown files are the ones to read; the PDFs are the same content for people.

| File | Read it when | What's in it |
|---|---|---|
| `../../docs/Crateo-MVP-PRD.md` | Building any feature | Scope M1–M10, user stories, acceptance criteria, edge cases, roles/permissions matrix, data model, correctness rules, non-functional requirements, release plan |
| `../../docs/Crateo-Backend-System-Design.md` | Touching structure, data, messaging, security, infra | The 9 modules and what each owns, api/core split and adapter pattern, MySQL schema-per-module, UUIDv7, tenancy, Elasticsearch pipeline, Debezium outbox, event catalogue, invoice saga, security/tokens, Socket.IO, deployment, testing |
| `../../docs/Crateo-Project-Brief.md` | Product or priority questions | Market realities, business model, competitors, full tech stack, timeline, **decisions log**, open questions |
| `../../docs/crateo-system-architecture.svg` | Orientation | System components and their 12 numbered interactions |

If code and docs disagree, the docs win until a decision changes them; flag the conflict instead of silently picking one. Live versions of the PRD and design are Claude docs (links in the Brief); the files here are exports from 28 Nov 2026.

## Current status
**No business code yet.** The build, dependencies, local infrastructure (`compose.yaml`) and this guidance exist. Week 1 work (30 Nov – 4 Dec 2026) is the foundation; see "First tasks" below. Web MVP code-complete target: **30 Dec 2026**.

## Tech stack (pinned)
- Java **21**, Maven multi-module, **Spring Boot 4.2.0** (Spring Framework 7.1, Spring Security 7.2, Hibernate 7). Security overrides for vulnerable transitive dependencies live in the parent `pom.xml` properties, each with the CVEs it fixes; remove one once Boot ships an equal or newer version.
- MySQL 8 (schema + user per module), Liquibase (`liquibase-core`, one `SpringLiquibase` bean per module).
- Kafka (Amazon MSK in prod) fed by **Debezium** reading each module's `outbox_event` table. No RabbitMQ.
- Elasticsearch (Elastic Cloud in prod) for Order, Inventory, Transaction only.
- Redis (ElastiCache in prod) — cache, rate limits, token revocation, Socket.IO store. Never a source of truth.
  Deployment requirements, from AuthModule's rate limits (Bucket4j on a standalone Lettuce client):
  - ElastiCache with **cluster mode disabled**, reached through its primary endpoint. Cluster mode enabled needs a `RedisClusterClient` and fails at startup today.
  - Rate-limit keys (`crateo:auth:rl:*`) expire, so `volatile-*` eviction can drop them under memory pressure and briefly reset limits and lockouts. Size Redis so it never reaches `maxmemory`, and alarm on the `Evictions` metric.
  - Replication is asynchronous: a failover can lose the last few counts. Accepted, since Redis is never the source of truth.
- Socket.IO via `com.corundumstudio.socketio:netty-socketio` 2.0.14, inside NotificationModule.
- UUIDv7 IDs via `com.github.f4b6a3:uuid-creator`; Argon2 passwords need `bcprov-jdk18on`.
- OpenAPI via springdoc 3.x; tests with JUnit, Testcontainers 2, ArchUnit.
- Hosting: AWS (ECS Fargate, RDS MySQL, MSK + MSK Connect, ElastiCache, S3, SES, Secrets Manager).

### Spring Boot 4 gotchas (don't copy Boot 3 snippets blindly)
- Starters are modular. Use `spring-boot-starter-webmvc` (not `-web`), `spring-boot-starter-security-oauth2-resource-server` (not `oauth2-resource-server`), `spring-boot-starter-kafka`, `spring-boot-starter-opentelemetry`. Each technology has its own test starter (e.g. `spring-boot-starter-webmvc-test`, `spring-boot-starter-security-test`).
- Testcontainers 2 artifacts are prefixed: `org.testcontainers:testcontainers-mysql`, `testcontainers-kafka`, `testcontainers-elasticsearch`, `testcontainers-junit-jupiter`; MySQL container class is `org.testcontainers.mysql.MySQLContainer`.
- Boot 4 uses Jackson 3 by default (`tools.jackson.*` packages; annotations stay in `com.fasterxml.jackson.annotation`). Check imports.
- Liquibase auto-configuration is deliberately **not** on the classpath (we use plain `liquibase-core`); every module wires its own `SpringLiquibase`.

## Repository layout
```text
mono-backend/
├─ pom.xml                         parent: Boot 4.2.0, versions, module list
├─ platform/
│  ├─ platform-contracts/          framework-free shared types: Money, Ids (UUIDv7), TenantId, error codes, EventEnvelope
│  ├─ platform-core/               web/error model, tenant context, idempotency, outbox writer, Kafka consumer support,
│  │                               Redis, tracing, per-module DataSource + Liquibase helpers
│  └─ platform-security/           the ONE SecurityFilterChain, JWT validation, permission vocabulary
├─ modules/<module>/
│  ├─ <module>-api/                PUBLIC: ports (interfaces), command/query DTOs (records), events, error codes
│  └─ <module>-core/               PRIVATE: domain, JPA entities, services, REST controllers, local adapters,
│                                  Kafka consumers, Liquibase changelog, ES indexer (if any)
├─ crateo-app/                     the only deployable: CrateoApplication, application.yml, cross-module tests
├─ infra/                          local MySQL init + Debezium connector config
└─ compose.yaml                    local MySQL, Kafka, Debezium Connect, Elasticsearch, Redis, Mailpit, S3Mock
```
Modules: `auth`, `customer`, `order`, `inventory`, `transaction`, `report`, `ai`, `notification`, `verification`, `storage`.

Packages: `com.crateo.<module>.api..` in `-api`, `com.crateo.<module>.core..` in `-core`, `com.crateo.platform.{contracts,core,security}..` in platform. `CrateoApplication` sits in `com.crateo` and scans everything.

## Architecture rules (non-negotiable)
1. **No module sees inside another.** A `-core` may depend on its own `-api`, other modules' `-api`, and `platform-*`. Never on another module's `-core`. Allowed `-api` dependencies are declared in each `-core/pom.xml`; adding one is an architecture decision, not a quick fix:

   | Core | May call these APIs |
   |---|---|
   | auth | customer, inventory, notification, verification |
   | customer | storage |
   | order | inventory, customer, transaction |
   | inventory | — |
   | transaction | order, customer |
   | report | order, inventory, transaction, customer |
   | ai | — |
   | notification | auth, customer, order, inventory, transaction (events) |
   | verification | notification |
   | storage | — |

2. **Ports and adapters.** Cross-module calls go through an interface in the callee's `-api` (e.g. `InventoryCommandApi`). Today a local adapter in the callee's `-core` implements it, selected by `crateo.modules.<m>.mode=local`; after a split, an HTTP adapter in `<m>-client` implements the same interface. Callers never know which.
3. **Treat every cross-module call as remote.** DTOs only (records of IDs, primitives, `Instant`, enums, `Money`), never entities. Every command carries an `idempotencyKey` and returns the first result on repeat. Queries are paged. Additive changes only; breaking changes get a new port version.
4. **No shared data.** Each module has its own MySQL schema and DB user (`crateo_<module>`), own Elasticsearch indices (`crateo-<module>-*`), own Redis prefix (`crateo:<module>:*`). No cross-schema joins or foreign keys; reference other modules by ID only.
5. **No transaction spans two modules.** Each module has its own `DataSource`, `EntityManagerFactory` and transaction manager (`<module>TransactionManager`). Cross-module workflows are sagas of local transactions with idempotent steps and a recovery job (see the invoice saga in the design doc).
6. **Events go out through the outbox only.** Write the business change and an `outbox_event` row in the same local transaction. Debezium publishes it to Kafka. Application code never calls `KafkaTemplate.send` for domain events.
7. **Consumers are idempotent.** Record `(event_id, consumer)` in the consumer module's `processed_event` table in the same transaction as the side effect.
8. **Topic and event naming.** Topics `crateo.<module>.<event>.v<n>` (e.g. `crateo.order.invoice-issued.v1`), key = aggregate ID (stock: `locationId:productId`). Event classes live in the producer's `-api`.
9. **Search is a derived copy.** The owning module indexes from its own Kafka events with `version_type=external` and updates `search_indexed_version`. Anything that must be exact (available stock, invoice balance, report totals) reads MySQL through the module's API, never Elasticsearch.
10. **One security configuration.** Only `platform-security` defines the `SecurityFilterChain`. AuthModule issues RS256 JWTs (15-min access, rotating 30-day refresh); every module validates locally via JWKS. Permission checks use the shared vocabulary, e.g. `@PreAuthorize("@authz.can('STOCK_ADJUST', #cmd.locationId())")`.
11. **Tenancy everywhere.** `business_id` on every tenant table (first column of composite indexes); Hibernate `@TenantId` fed from `TenantContext`; no native query may skip the tenant filter. MySQL has no row-level security, so the tenant-isolation test suite is mandatory.
12. **REST routes are prefixed by module:** `/<module>/api/v1/**`, so a gateway can route a split-out module later. Controllers map only `/api/v1/...`: `platform-core` adds `/<module>` from the module's `ModuleRoutePrefix` bean, and a split-out service gets it from its context path. Token-free routes go under `/api/v1/public/...`. No path segment repeats the module or the controller's base path (e.g. `@RequestMapping("/api/v1/public/email")` + `@PostMapping("/verify")`).

## Correctness rules for money and stock
- **No floats, ever.** Money = `BIGINT` kobo + `CHAR(3)` currency (`Money` record with `long minor`). Quantities = `BIGINT` in base units. Average cost = `DECIMAL(18,4)` / `BigDecimal`, `RoundingMode.HALF_EVEN`. Never `double`/`float`.
- **The stock ledger is append-only.** On-hand changes only by posting a `stock_movement`; corrections are reversing movements. Balance update and movement insert happen in one transaction, with `SELECT … FOR UPDATE` (or optimistic `version`) on the balance row.
- **Invoice numbers are gapless** per business: assigned only at issue, from a counter row locked in the issuing transaction. Issued invoices are immutable; mistakes are voided (number kept) and reissued.
- **VAT** is 7.5% standard / zero-rated / exempt per line, rounded to the kobo with banker's rounding.
- **IDs** are UUIDv7 (`Ids.newId()`), stored as `BINARY(16)`; never `UUID.randomUUID()` for primary keys.
- **Time** is stored in UTC (`DATETIME(6)`, `Instant`) and displayed in Africa/Lagos.
- Every create/update/void/reversal is attributable (actor, time) via the ledger or `audit_event`.

## Conventions
- **Package layout inside `<module>-core`** (`com.crateo.<module>.core.*`), grouped by kind, not by feature. Folder names are singular except `enums`:
  `config` (configuration, properties, `@<Module>Transactional`), `constant` (`*Constants`), `entity`, `enums`, `repo` (`<Entity>Repo`), `repo.specs` (`<Entity>Specs`: JPA `Specification`s for queries with 3 or more optional filters, built from platform-core's `Specs`), `model` (internal records and projections), `service` (interfaces, with the `@Validated` constraints and Javadoc) and `service.impl` (`<Name>Impl`), `component` (non-service beans), `job` (scheduled jobs), `listener` (in-process event listeners, `<Event>Listener`), `util` (static helpers), `adapter` (`Local<Module>Api` and other implementations of the module's own `-api` ports), `controller`, `dto.request` (`<Name>Req`) and `dto.response` (`<Name>Res`).
  When `model`, `service`, `dto` or `constant` grows large, split it by area **inside** the kind: kind first, then area, e.g. `model.invite`, `service.invite` + `service.impl.invite`, `dto.request.invite`, `constant.invite` (AuthModule uses `invite`, `member`, `role`, `session`, `signup`, `password`, `user`, `security`; InventoryModule uses `location`, `category`, `product`, with a product's units inside `product`). Constants and request bodies used across the whole module stay at the root (`constant.InventoryConstants`, `dto.request.StatusReq`). Each sub-package of a `@NullMarked` package gets its own `package-info.java`, since sub-packages don't inherit it.
- **Inside `<module>-api`** (`com.crateo.<module>.api`): the ports (`<Module>Api`) and `<Module>ApiConstants` at the root; port records in `dto.command` (`<Verb><Noun>Command`, always with an `idempotencyKey`), `dto.query` (`<Noun>Query`) and `dto.result` (`<Verb><Noun>Result`). Not `Req`/`Res`: those are REST bodies in `-core`.
- Every service is an interface with an `Impl`, even with one implementation; callers depend on the interface.
- Records for DTOs, commands, queries and events. No Lombok unless the team decides otherwise.
- Query parameters go in one DTO bound with `@Valid @ModelAttribute`, never loose `@RequestParam`s. These query DTOs are the one exception to records: they are classes with setters, so a paged list's DTO extends `CursorPageReq` (`platform-core` `web`: `cursor`, `size`, `sortDir`) and adds only its filters. Request bodies stay records.
- Validate inputs with Jakarta Validation at the API boundary; errors as RFC 9457 `ProblemDetail` with stable error codes.
- Success bodies use the envelope in `platform-contracts` (`com.crateo.platform.contracts.response`): `ApiResult<T>` (`{"data": …}`) for one value, `ApiPage<T>` (`{"data": […], "page": {"nextCursor", "hasMore"}}`, built from a `CursorPage`) for lists. A `204` has no body. The JWKS endpoint is the only exception, since RFC 7517 fixes its format.
- Liquibase changelogs at `<module>-core/src/main/resources/db/changelog/<module>/db.changelog-master.yaml`; never edit a merged changeset.
- Configuration via `application.yml` + environment variables; no secrets in the repo.
- Every feature ships with tests: unit tests for rules (costing, VAT, conversions), module tests with Testcontainers, contract tests per `-api` port, and the tenant-isolation suite.

## First tasks (week 1 foundation)
1. `platform-contracts`: `Money`, `Ids` (UUIDv7), `TenantId`, `EventEnvelope`, error codes.
2. `platform-core`: per-module DataSource/JPA/transaction-manager/`SpringLiquibase` wiring; `TenantContext`; idempotency store; outbox writer; `processed_event` consumer support; `ProblemDetail` handler.
3. `platform-security`: the `SecurityFilterChain`, JWT resource server config, `authz` bean.
4. Replace the temporary bootstrap data source in `application.yml` with the per-module ones.
5. ArchUnit tests in `crateo-app/src/test` enforcing rules 1, 4 and 6 above.
6. AuthModule and CustomerModule basics (sign-up, invites, business profile), then follow the PRD build plan.

## Local development
```bash
docker compose up -d                                   # MySQL, Kafka, Debezium Connect, Elasticsearch, Redis, Mailpit, S3Mock
curl -X POST -H "Content-Type: application/json" \
  --data @infra/debezium/crateo-outbox-connector.json http://localhost:8083/connectors
mvn -q -DskipTests verify                              # build all modules
CRATEO_AUTH_EPHEMERAL_KEY=true CRATEO_S3_ENDPOINT=http://localhost:9090 \
  mvn -pl crateo-app spring-boot:run                   # run on :8090 with a throwaway signing key and S3Mock
```
Using containers you already run instead of `compose.yaml`: run `infra/mysql/init/01-crateo-schemas.sql` once as root on that MySQL, put host overrides in the gitignored `crateo-app/src/main/resources/application-local.yml`, start with `SPRING_PROFILES_ACTIVE=local`, and keep connector variants in gitignored `infra/debezium/*.local.json`. Never commit another stack's credentials.
Mailpit UI: http://localhost:8025. S3Mock (bucket `crateo-files`): http://localhost:9090. Socket.IO port: 9099 (configurable).
Leave `CRATEO_S3_ENDPOINT` unset in AWS: StorageModule then uses the real S3 endpoint and the task role's credentials.
StorageModule keeps public files (logos) under `public/` and private ones under `private/`. Public files get permanent links to the bucket's own URL, so in AWS the bucket policy must allow anonymous `s3:GetObject` on `public/*` only, with `BlockPublicPolicy` and `RestrictPublicBuckets` off for that bucket and ACLs disabled. `CRATEO_STORAGE_PUBLIC_BASE_URL` can point the links at a CDN later.

## Open decisions (ask before assuming)
Negative stock allowed or blocked; email+password vs phone+OTP sign-in; returns/credit notes in MVP; per-customer price lists; AWS region; ECS vs EKS; MSK provisioned vs serverless; one Debezium connector vs one per module. NIN validation is parked — don't build it.
