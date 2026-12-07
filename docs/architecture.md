# Architecture

## Overview

Booking Engine is one Spring Boot application (a modular monolith), not a set of
microservices. The reason is in the project spec: the core guarantees — no double
booking, no duplicate charge — are consistency problems that one database and one
transaction solve directly. Splitting into services would trade that guarantee for
sagas and eventual consistency before the core design is even proven.

The monolith has five internal modules with strict boundaries (enforced by ArchUnit),
and three backing services: PostgreSQL (source of truth), Redis (disposable, speed
only), and a message broker (at-least-once event delivery via the outbox pattern).

## High-level diagram

```mermaid
flowchart TB
    Client["Client\n(Swagger UI / k6 load test / API consumer)"]

    subgraph App["Booking Engine — Spring Boot Modular Monolith"]
        direction TB
        Platform["platform\nauth · rate limiting · idempotency · error handling"]
        Catalog["catalog\nevents · venues · seats · availability reads"]
        Booking["booking\nholds · confirm · cancel · state machine"]
        Payment["payment\nprovider interface · mock provider · reconciliation"]
        Events["events\noutbox writer · publisher · consumers"]

        Platform --> Catalog
        Platform --> Booking
        Booking --> Payment
        Booking --> Events
        Payment --> Events
    end

    PG[("PostgreSQL\nsource of truth")]
    Redis[("Redis\nTTL cache · rate-limit counters")]
    Broker[("Message broker\n(Kafka or lighter)")]
    MockPay[["Mock Payment Provider\n(fails, times out, late-responds)"]]
    Notif["Notification consumer"]

    Client -->|"REST /api/v1\nJWT"| Platform

    Catalog -->|reads/writes| PG
    Booking -->|"row locks /\nconditional updates"| PG
    Payment -->|payment rows| PG
    Events -->|"outbox row,\nsame transaction"| PG

    Catalog -.->|cache seat availability| Redis
    Booking -.->|hold TTL hints| Redis
    Platform -.->|token-bucket counters| Redis

    Payment -->|network call| MockPay

    Events -->|publish unpublished rows| Broker
    Broker --> Notif
    Notif -->|dedupe via processed_events| PG

    classDef db fill:#1f2937,stroke:#9ca3af,color:#fff
    classDef ext fill:#374151,stroke:#9ca3af,color:#fff,stroke-dasharray: 4 3
    class PG,Redis,Broker db
    class MockPay,Notif ext
```

**Legend:** solid arrows are writes/reads against the source of truth or a required
call; dashed arrows are best-effort paths to Redis — if Redis is empty or down, the
same requests still succeed, just slower, by falling back to PostgreSQL.

## Components

| Module / service | Owns | Talks to others via |
| --- | --- | --- |
| `catalog` | events, venues, seats, availability queries | interfaces only; no other module reads its tables |
| `booking` | holds, confirmation, cancellation, the booking state machine, seat-locking logic | calls `payment` and writes `events`' outbox in the same transaction |
| `payment` | provider interface, mock provider, retries, reconciliation | network boundary to the mock provider; never shares a DB transaction with it |
| `events` | outbox writer, publisher, consumers | polls its own table; publishes to the broker; consumers dedupe via `processed_events` |
| `platform` | authentication, rate limiting, idempotency handling, config, error handling | sits in front of every request; no business logic |
| PostgreSQL | all durable state: catalogue, bookings, payments, idempotency keys, outbox | the only thing anything is ultimately consistent with |
| Redis | TTL cache for availability, rate-limit counters, hold-expiry hints | never the lock, never authoritative — can be lost without losing data |
| Broker | at-least-once delivery of domain events out of the outbox | decouples booking commits from notification/analytics side effects |

## Why the arrows look like this

- Every write lands in PostgreSQL first. A booking, its seat updates, and its outbox
  event commit together or not at all — that single transaction is what makes the
  "no double booking, no lost event" guarantee possible without a saga.
- Redis sits beside the write path, never inside it. `booking` and `catalog` update
  Redis after the PostgreSQL transaction commits; if that update is skipped (crash,
  Redis down), the next read falls back to PostgreSQL and repairs the cache.
- `events` is the only path to the broker. Nothing publishes directly from `booking`
  or `payment` — they only ever write an outbox row, so a notification can never fire
  for a booking that didn't actually commit.
- `payment` calls the mock provider over what is modeled as a real network boundary
  (timeouts, retries, circuit breaker), but never while a database transaction is
  open — the attempt is recorded, committed, then the provider is called, then the
  outcome is recorded in a second transaction.

## Booking flow — sequence diagram

Covers the full happy path plus the three outcomes that matter for the resume
claims: a lost seat race, a payment decline, and a payment timeout. Idempotency and
the outbox are shown as first-class steps, not afterthoughts.

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant P as platform<br/>(auth, idempotency)
    participant B as booking
    participant PM as payment
    participant MP as Mock Payment Provider
    participant DB as PostgreSQL
    participant R as Redis
    participant PUB as outbox publisher
    participant BR as Broker
    participant N as notification consumer

    rect rgb(30,41,59)
    Note over C,DB: 1. Hold seats
    C->>P: POST /bookings/holds {eventId, seatIds}
    P->>B: forward (authenticated)
    B->>DB: BEGIN
    B->>DB: UPDATE seats SET status='HELD'<br/>WHERE id = ANY(sortedSeatIds) AND status='AVAILABLE'
    DB-->>B: rows affected

    alt affected rows < requested count
        B->>DB: ROLLBACK
        B-->>C: 409 Conflict — seats already taken
    else affected rows = requested count
        B->>DB: INSERT booking(status=HELD, hold_expires_at)<br/>INSERT booking_seats
        B->>DB: COMMIT
        B->>R: SET hold:{bookingId} TTL = holdWindow
        B-->>C: 201 Created {bookingId, expiresAt}
    end
    end

    rect rgb(30,41,59)
    Note over C,N: 2. Confirm (pay) — idempotent
    C->>P: POST /bookings/{id}/confirm<br/>Idempotency-Key: K
    P->>DB: INSERT idempotency_keys(user, key, requestHash) [unique]

    alt key seen before, same request hash
        P-->>C: 200 — stored response replayed, no side effect re-run
    else key seen before, different request hash
        P-->>C: 422 — key reused for a different request
    else first time this key is used
        P->>B: forward
        B->>DB: UPDATE booking SET status='PENDING_PAYMENT'
        B->>DB: COMMIT
        B->>PM: attemptPayment(bookingId, amountCents)
        PM->>DB: INSERT payments(status=PENDING, idempotencyKey)
        PM->>DB: COMMIT
        PM->>MP: charge(providerRef)

        alt payment succeeds
            MP-->>PM: SUCCESS
            PM->>DB: BEGIN
            PM->>DB: UPDATE payments SET status='SUCCEEDED'
            PM->>DB: UPDATE booking SET status='CONFIRMED'
            PM->>DB: INSERT outbox_events(type='BookingConfirmed', payload)
            PM->>DB: COMMIT
            PM-->>B: success
            B->>R: update seat-availability cache (sold)
            B->>P: store response body under idempotency key
            B-->>C: 200 CONFIRMED
        else payment declined
            MP-->>PM: DECLINED
            PM->>DB: UPDATE payments SET status='FAILED'
            PM->>DB: UPDATE booking SET status='HELD'<br/>(or 'EXPIRED' on a hard decline)
            PM->>DB: COMMIT
            PM-->>B: failure
            B-->>C: 422 — payment failed, seats kept until expiry
        else provider times out
            MP--xPM: no response within timeout
            PM->>DB: UPDATE payments SET status='UNKNOWN'
            PM->>DB: COMMIT
            PM-->>B: outcome unknown
            B-->>C: 202 — pending, resolved by reconciliation
            Note over PM,DB: a reconciliation job later asks the provider<br/>for the real status using providerRef
        end
    end
    end

    rect rgb(30,41,59)
    Note over DB,N: 3. Reliable delivery — outbox to notification
    loop poll every few hundred ms
        PUB->>DB: SELECT ... WHERE published_at IS NULL<br/>FOR UPDATE SKIP LOCKED
        PUB->>BR: publish(event)
        BR-->>PUB: ack
        PUB->>DB: UPDATE outbox_events SET published_at = now()
    end
    BR->>N: deliver BookingConfirmed (at-least-once, maybe redelivered)
    N->>DB: check processed_events(consumer, eventId)
    alt already processed
        N->>N: discard — duplicate delivery
    else not yet processed
        N->>N: send notification (mock email / log line)
        N->>DB: INSERT processed_events(consumer, eventId)
    end
    end
```

**What this diagram is proving:**

- The seat race is settled by one conditional `UPDATE` inside a transaction, not by
  application-level locking — a lost race is a normal 409, not an exception path.
- Idempotency is checked *before* any booking/payment logic runs, so a retried
  confirm with the same key never re-attempts the charge.
- No database transaction spans the call to the payment provider — the attempt is
  committed, then the network call happens, then the outcome is committed separately.
  This is what makes the timeout branch safe: a crash between those two transactions
  leaves a `PENDING`/`UNKNOWN` payment for reconciliation to resolve, never a silent
  double charge.
- The outbox row is written in the *same* transaction as `BookingConfirmed`, so the
  publisher and consumer can be killed and restarted at any point without losing the
  event or notifying twice — `processed_events` absorbs the at-least-once redelivery.

Not shown here (covered by their own sections of the spec): the hold-expiry sweeper,
which runs independently of any request using `SELECT ... FOR UPDATE SKIP LOCKED`;
and the Redis-down fallback path, which is a cache-read concern, not a booking-flow
concern.
