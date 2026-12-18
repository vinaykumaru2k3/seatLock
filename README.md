# Booking Engine

A ticket-booking backend built to prove correctness under concurrent load: no
double-booked seat, no duplicate charge, no lost event. It's a modular monolith in
Java and Spring Boot, backed by PostgreSQL, Redis, and a message broker — not a demo
CRUD app. There is no required frontend; Swagger UI and a load-test script are the
interface.

## Status

**Phase 1 in progress.** The application creates its tables through Liquibase and serves
the read-only catalogue: a paged, filterable list of events and each event's seat map.
Errors come back in one JSON shape (RFC 7807 problem details) with a stable `code`.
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
./mvnw verify                                            # build and test
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev    # start on http://localhost:8080 with demo data
```

Liquibase creates the tables on the first start. The `dev` profile also loads demo data:
3 venues, 6 events (one draft, one cancelled) and 100 seats per event. Without the
profile, the tables start empty.

| Endpoint | What it returns |
| --- | --- |
| `GET /api/v1/events?city=&from=&to=&page=0&size=20` | Published events, earliest first; `from`/`to` are ISO-8601 instants such as `2027-01-01T00:00:00Z`; `size` is at most 100 |
| `GET /api/v1/events/{id}/seats` | Every seat of the event with its status and price; 404 for unknown or draft events |

Try them in Swagger UI at http://localhost:8080/swagger-ui.html. `docker compose up`
for the full stack lands later in Phase 1.

## Results

Not yet — load-test numbers land with Phase 7, replacing any estimated figures.

## Tech stack

Java 21 · Spring Boot 4 · PostgreSQL · Redis · Kafka (or a lighter broker) ·
Liquibase · Resilience4j · Spring Security (JWT) · springdoc OpenAPI · Testcontainers ·
Micrometer/Prometheus/Grafana · k6 · Docker/Docker Compose · GitHub Actions ·
Google Cloud Run + Cloud SQL
