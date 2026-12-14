# Crateo backend

Spring Boot 4 modular monolith for Crateo, a supply chain and inventory platform for distributors. Ten business modules (Auth, Customer, Order, Inventory, Transaction, Report, AI, Notification, Verification, Storage) run in one deployable, and each can be split into its own service later.

**Status:** foundation in progress. `platform-contracts` (Money, UUIDv7 IDs, TenantId, error codes, event envelope, cursor pagination, idempotency keys) is in place; `platform-core`, `platform-security` and the business modules are next.

## Prerequisites
- JDK 21
- Maven 3.9+
- Docker Desktop (for local infrastructure and Testcontainers)

## Getting started
```bash
# 1. Start local infrastructure
docker compose up -d

# 2. Register the Debezium outbox connector (once per fresh Kafka Connect)
curl -X POST -H "Content-Type: application/json" \
  --data @infra/debezium/crateo-outbox-connector.json http://localhost:8083/connectors

# 3. Build
mvn -q -DskipTests verify

# 4. Run
CRATEO_S3_ENDPOINT=http://localhost:9090 mvn -pl crateo-app spring-boot:run
```
Health check: http://localhost:8090/actuator/health · Email inbox (Mailpit): http://localhost:8025 · S3Mock: http://localhost:9090

The app port can be overridden with `CRATEO_SERVER_PORT`.

### Using existing local infrastructure
If you already run MySQL, Kafka, Redis or Debezium in Docker, you can use them instead of `compose.yaml`:
1. Create Crateo's schemas and users once, as root: `docker exec -i <mysql-container> sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD"' < infra/mysql/init/01-crateo-schemas.sql`
2. Put host overrides (e.g. `spring.kafka.bootstrap-servers`) in `crateo-app/src/main/resources/application-local.yml` (gitignored) and run with `SPRING_PROFILES_ACTIVE=local`.
3. Copy the Debezium connector to `infra/debezium/crateo-outbox-connector.local.json` (gitignored) and change its Kafka hosts to yours.
4. Start only what you're missing, e.g. `docker compose up -d mailpit`.

Optional: add the Maven wrapper with `mvn wrapper:wrapper` so everyone builds with the same Maven version.

## Project layout
| Path | What it is |
|---|---|
| `platform/platform-contracts` | Shared framework-free types (Money, IDs, events) |
| `platform/platform-core` | Shared runtime infrastructure |
| `platform/platform-security` | The single security configuration |
| `modules/<m>/<m>-api` | A module's public contract |
| `modules/<m>/<m>-core` | A module's private implementation |
| `crateo-app` | The deployable application |
| `infra/` | Local MySQL and Debezium setup |

## Documentation
- Rules for contributors and AI assistants: [AGENTS.md](AGENTS.md)
