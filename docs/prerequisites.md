# Prerequisites

Everything needed to go from an empty folder to the shipped, deployed project —
grouped by when you actually need it, not dumped as one flat list. Install the
"Day 1" section now; everything else can wait until its phase starts.

## Knowledge prerequisites

You don't need to be an expert in all of these before starting, but you should be
comfortable enough to read docs as you go:

| Area | Why it matters here |
| --- | --- |
| Java + Spring Boot basics | The whole app is built on it |
| SQL, transactions, isolation levels | The core guarantee (no double booking) lives here |
| REST API design | Shapes every endpoint in the spec |
| Basic Docker | Local run and packaging depend on it |
| Git | Small-step commits are part of the deliverable |

Concepts you'll learn *by building this project* rather than needing upfront:
row locking (`FOR UPDATE`, `SKIP LOCKED`), optimistic locking, the outbox pattern,
idempotency keys, token-bucket rate limiting, Testcontainers. The spec is written
so each of these is introduced exactly where it's needed.

## Day 1 — install before writing any code

| Tool | Version | Check with | Used for |
| --- | --- | --- | --- |
| JDK | 21 (LTS) | `java -version` | Language runtime |
| Maven or Gradle | latest stable | `mvn -v` / `gradle -v` | Build |
| Docker Desktop | latest | `docker --version` | Local Postgres/Redis/broker, packaging |
| Docker Compose | bundled with Docker Desktop | `docker compose version` | Bring up the whole stack with one command |
| Git | latest | `git --version` | Version control |
| An IDE | IntelliJ IDEA (Community is fine) or VS Code + Java extensions | — | Development |
| curl or httpie | any | `curl --version` | Quick API checks before Swagger UI is wired up |

Nice to have from Day 1 but not blocking:

- A Postgres GUI (DBeaver, TablePlus, or psql) to inspect the schema as you build it.
- Postman or Insomnia, if you prefer that to curl/Swagger.

## Phase 1 — Foundation

Covers: project skeleton, schema, catalogue APIs, authentication, Docker Compose, CI.

| Need | Notes |
| --- | --- |
| Spring Initializr output or manual `pom.xml`/`build.gradle` | Spring Boot 4.1.x, Java 21 |
| PostgreSQL image | via Docker Compose — no local install needed |
| Liquibase | dependency only; no separate install |
| Spring Security + JWT library | e.g. `io.jsonwebtoken` (jjwt) or Spring's own OAuth2 resource server support |
| springdoc-openapi dependency | gives you Swagger UI for free |
| A GitHub repository | CI needs somewhere to run |
| GitHub Actions enabled on the repo | free for a public repo; check minutes if private |

Nothing here requires an external account beyond GitHub.

## Phase 2 — Correct booking core

Covers: holds, confirm, cancel, the locking approaches, the many-thread proof test.

| Need | Notes |
| --- | --- |
| Testcontainers dependency | needs Docker running locally and in CI |
| JUnit 5 + an `ExecutorService`-based test harness | no new install, just test code |
| Nothing new to install | this phase is pure design + code on top of Phase 1's stack |

## Phase 3 — Holds and caching

| Need | Notes |
| --- | --- |
| Redis image | add to `docker-compose.yml`; Spring Data Redis or Lettuce client dependency |
| Spring `@Scheduled` or a lightweight scheduler | for the hold-expiry sweeper |

## Phase 4 — Reliability

| Need | Notes |
| --- | --- |
| Resilience4j dependencies | timeouts, retry, circuit breaker, bulkhead |
| A mock payment provider | hand-rolled module, or WireMock dependency if you'd rather stub over HTTP |
| Nothing external | idempotency keys and reconciliation are built on Postgres you already have |

## Phase 5 — Events

| Need | Notes |
| --- | --- |
| Pick a broker | Kafka (strongest resume signal), RabbitMQ, or Redis Streams — add its image to Compose |
| Kafka only: `cp-kafka`/`cp-zookeeper` (or KRaft-mode single image) Docker images | heavier to run locally; budget extra RAM |
| A Kafka/AMQP client dependency | `spring-kafka`, or the RabbitMQ equivalent |

If Kafka setup stalls progress, the spec explicitly says to swap in a lighter broker
first — this is a documented, acceptable substitution, not a shortcut to be ashamed of.

## Phase 6 — Protection

| Need | Notes |
| --- | --- |
| Nothing new to install | rate limiting runs on the Redis you already have; this phase is Lua scripts + Spring Security config |

## Phase 7 — Operability

| Need | Notes |
| --- | --- |
| Micrometer + Prometheus registry dependency | metrics export |
| Prometheus image | add to Compose |
| Grafana image | add to Compose; export the dashboard JSON into the repo |
| k6 **or** JMeter | install locally: `brew install k6` / `choco install k6` / download JMeter — pick one, the spec treats them as equivalent |

## Phase 8 — Ship

| Need | Notes |
| --- | --- |
| A Google Cloud account | free tier is enough |
| `gcloud` CLI | `gcloud --version`; run `gcloud auth login` (interactive — do this yourself, not via an agent) |
| A GCP project with billing enabled (even if staying in free tier) | required to enable APIs |
| Cloud Run API, Cloud SQL Admin API, Secret Manager API enabled | `gcloud services enable run.googleapis.com sqladmin.googleapis.com secretmanager.googleapis.com` |
| Cloud SQL for PostgreSQL instance | can start as the smallest/free tier instance |
| Managed Redis (Memorystore) or a documented substitute | Memorystore has no free tier — note cost, or run Redis in a container on Cloud Run/Compute as a documented trade-off |
| A container registry | Artifact Registry (GCP-native) is simplest alongside Cloud Run |
| GitHub Actions secrets configured | GCP service account key or Workload Identity Federation, so CI can deploy |

## Running checklist (sanity check before each phase starts)

- [ ] `docker compose up` brings up everything the current phase needs, with no manual steps
- [ ] `mvn test` / `gradle test` passes locally before pushing
- [ ] CI is green on `main` before starting the next phase
- [ ] The decision record for anything decided this phase is written the same day (per the spec's own rule — it's cheap now, expensive later)

## What you do *not* need

- A Kubernetes cluster, service mesh, or multi-region setup — explicitly out of scope.
- A real payment provider account — the mock provider is the point.
- A frontend framework — Swagger UI plus a load-test script is the interface.
- Multiple GCP projects or a staging/prod split beyond "a test environment on merge to main."
