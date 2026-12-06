# Architecture

## Layers

```
HTTP ──> Controller ──> Service ──> Repository ──> Database
            │              │
         DTO records   domain rules, transactions
            │
   GlobalExceptionHandler (one error shape for everything)
```

- **Controllers** are thin: parse/validate input, call one service method,
  map the result to a response DTO. No business rules, no repository access.
- **Services** own the business rules and the transaction boundaries.
  `AccountService` owns the account lifecycle; `TransferService` owns money
  movement. A rule that must hold "no matter which endpoint is called" lives
  here, never in a controller.
- **Repositories** are Spring Data interfaces — no hand-written SQL for CRUD,
  so the same code runs on H2 (local/test) and Oracle (production profile).
- **Entities** never cross the API boundary; DTO records do.

## Data model

```mermaid
erDiagram
    ACCOUNTS ||--o{ TRANSACTION_ENTRIES : "has entries"
    ACCOUNTS {
        bigint id PK
        varchar account_number UK
        varchar holder_name
        varchar email
        varchar account_type
        decimal balance "19,2"
        varchar status
        bigint version "optimistic lock"
        timestamp created_at
        timestamp updated_at
    }
    TRANSACTION_ENTRIES {
        bigint id PK
        bigint account_id FK
        varchar entry_type "DEBIT or CREDIT"
        decimal amount "19,2"
        decimal balance_after "19,2"
        varchar reference_id "shared per transfer"
        varchar idempotency_key
        varchar description
        timestamp created_at
    }
```

In words: one account has many ledger entries. A transfer creates exactly
two entries with the same `reference_id` — a DEBIT against the source
account and a CREDIT against the target — so the pair can always be found,
checked, and audited together.

## The ledger model

`transaction_entries` is **append-only**: rows are inserted, never updated
or deleted. Consequences worth having:

- The balance is *provable*: replay an account's entries in order and you
  must arrive at `accounts.balance`. Any drift is detectable by a simple
  reconciliation query.
- Statements are free: an entry already carries `balanceAfter`, so a
  statement page needs no running-total computation.
- Mistakes are corrected the way accountants correct them — with a
  compensating entry — not by editing history.

## Transaction & idempotency decisions

- **One transfer = one DB transaction.** `TransferService.transfer()` is
  annotated `@Transactional`; the two balance updates and the two ledger
  inserts commit or roll back as a unit.
- **Optimistic locking** (`@Version` on `Account`) guards concurrent
  transfers touching the same account: the loser fails with a concurrency
  exception and can be retried, instead of silently losing an update.
  (In a high-throughput core, this is where you'd switch to row locks —
  `SELECT … FOR UPDATE` in a deterministic account-id order to avoid
  deadlocks — or to a queued posting model.)
- **Idempotency-Key header.** Network retries are a fact of life, and a
  retried transfer that executes twice is a money bug. The key is stored on
  both ledger rows. Same key + same payload → the original `TransferResponse`
  is rebuilt from the stored rows and returned. Same key + different payload
  → `409 Conflict`, because that is a client bug, not a retry.

## Status lifecycle

```
ACTIVE ──> FROZEN ──> ACTIVE        (freeze is reversible)
ACTIVE ──> CLOSED                   (only at zero balance)
FROZEN ──> CLOSED                   (only at zero balance)
CLOSED ──> (nothing)                (terminal)
```

The rules live in `AccountStatus.canTransitionTo(...)`, so they are unit
testable without a database and identical for every caller.

## How this would scale

- **Stateless service tier** — the API holds no session state, so instances
  scale horizontally behind a load balancer; all consistency lives in the
  database, where it belongs for money.
- **Database first bottleneck** — the ledger is insert-mostly and indexed by
  `account_id` and `reference_id`, which partitions cleanly (by account or
  by month) when a single node stops being enough.
- **Posting throughput** — hot accounts (settlement accounts that every
  transfer touches) are the classic contention point; the production answer
  is per-account sequencing or a two-phase posting queue, not bigger hardware.
- **Read scaling** — statements are read-heavy and tolerate slight lag, so
  they are the first candidate for a read replica or a cached statement view.
- **What I'd add next** — authentication/authorization (Spring Security +
  JWT), Flyway migrations instead of `ddl-auto`, structured audit logging,
  and Testcontainers tests against a real Oracle XE instead of only H2.
