# Crateo backend

Spring Boot 4 modular monolith for Crateo, a supply chain and inventory platform for distributors. Nine business modules (Auth, Customer, Order, Inventory, Transaction, Report, AI, Notification, Verification) run in one deployable, and each can be split into its own service later.

**Status:** project skeleton. Build and dependencies are in place; no business code yet.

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
mvn -pl crateo-app spring-boot:run
```
Health check: http://localhost:8080/actuator/health · Email inbox (Mailpit): http://localhost:8025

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
- Product requirements: `../../docs/Crateo-MVP-PRD.md`
- Backend system design: `../../docs/Crateo-Backend-System-Design.md`
- Project brief and decisions log: `../../docs/Crateo-Project-Brief.md`
- Architecture diagram: `../../docs/crateo-system-architecture.svg`
- Rules for contributors and AI assistants: [AGENTS.md](AGENTS.md)
