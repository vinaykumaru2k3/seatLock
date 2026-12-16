# Booking Engine

A ticket-booking backend built to prove correctness under concurrent load: no
double-booked seat, no duplicate charge, no lost event. It's a modular monolith in
Java and Spring Boot, backed by PostgreSQL, Redis, and a message broker — not a demo
CRUD app. There is no required frontend; Swagger UI and a load-test script are the
interface.

## Status

**Phase 1 in progress.** The application starts, connects to PostgreSQL, and creates the
`venues`, `events` and `seats` tables through Liquibase. There are no endpoints yet.
This README will grow a dated results table as each phase lands.

| Phase | Goal | Status |
| --- | --- | --- |
| 0. Design | Spec, architecture diagram, prerequisites | ✅ Done |
| 1. Foundation | Skeleton, schema, catalogue APIs, auth, Docker Compose, CI | 🟨 In progress |
| 2. Correct booking core | Holds, confirm, cancel, locking, state machine | ⬜ Not started |
| 3. Holds and caching | Expiry sweeper, Redis cache, fallback | ⬜ Not started |
| 4. Reliability | Idempotency, mock payment, retries, reconciliation | ⬜ Not started |
| 5. Events | Outbox, publisher, broker, notification consumer | ⬜ Not started |
| 6. Protection | Rate limiting, security hardening, audit logging | ⬜ Not started |
| 7. Operability | Metrics, dashboard, health checks, load tests | ⬜ Not started |
| 8. Ship | Cloud deployment, docs, decision records, 100x notes | ⬜ Not started |

Phases 1–4 are the minimum worth showing on a resume; 5–8 raise it from good to strong.

## Documentation

- [`docs/architecture.md`](docs/architecture.md) — high-level component diagram
  (modules + backing services) and a sequence diagram of the booking flow
  (hold → confirm → payment → outbox → notification).
- [`docs/prerequisites.md`](docs/prerequisites.md) — everything needed to build this,
  phase by phase: tooling, accounts, and a running checklist.
- `docs/decisions/` — one short decision record per major choice (locking approach,
  isolation level, outbox vs. direct publish, broker choice, cache invalidation).
  Added as each decision is made.
- `docs/load-test-results.md` — dated tables of measured throughput and latency.
  Added once load tests exist.

## Architecture at a glance

Five modules behind strict boundaries — `catalog`, `booking`, `payment`, `events`,
`platform` — in one Spring Boot deployable. PostgreSQL is the source of truth for
every write; Redis is disposable and only ever speeds things up; domain events leave
through a transactional outbox so a notification never fires for a booking that
didn't commit. Full diagrams in [`docs/architecture.md`](docs/architecture.md).

## How to run

Requires JDK 21 and Docker. Start PostgreSQL before running the application:

```bash
docker run -d --name seatlock-postgres -e POSTGRES_DB=seatlock -e POSTGRES_USER=seatlock -e POSTGRES_PASSWORD=seatlock -p 5432:5432 -v seatlock-pgdata:/var/lib/postgresql/data postgres:17-bookworm
```

That creates the container once. Later, use `docker start seatlock-postgres`. The
credentials are for local development only. The tests don't use this database: they
start a temporary PostgreSQL of their own, so they only need Docker to be running.

```bash
./mvnw verify             # build and test
./mvnw spring-boot:run    # start on http://localhost:8080
```

Liquibase creates the tables on the first start. There are no endpoints yet, so a 404
is expected. `docker compose up` for the full
stack lands later in Phase 1.

## Results

Not yet — load-test numbers land with Phase 7, replacing any estimated figures.

## Tech stack

Java 21 · Spring Boot 4 · PostgreSQL · Redis · Kafka (or a lighter broker) ·
Liquibase · Resilience4j · Spring Security (JWT) · springdoc OpenAPI · Testcontainers ·
Micrometer/Prometheus/Grafana · k6 · Docker/Docker Compose · GitHub Actions ·
Google Cloud Run + Cloud SQL
