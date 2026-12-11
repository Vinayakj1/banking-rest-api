# banking-rest-api

[![CI](https://github.com/Vinayakj1/banking-rest-api/actions/workflows/ci.yml/badge.svg)](https://github.com/Vinayakj1/banking-rest-api/actions/workflows/ci.yml)

A small but production-shaped **core-banking REST API** built with Spring Boot: accounts, atomic money transfers, and an append-only transaction **ledger** — modelled on how real banking systems keep money consistent, not on how tutorials do.

Built with synthetic data only. No proprietary code, no real customer data.

## Why this project exists

Moving money is easy to demo and hard to do correctly. This project focuses on the parts that actually matter in banking software:

- A transfer must never half-happen (debit without credit).
- Money must never be represented as a `double`.
- A retried request must never move money twice.
- An auditor must be able to replay history and arrive at today's balance.

## Features

- **Accounts** — create (with validation), fetch, list (paged), and change status through a guarded lifecycle (`ACTIVE → FROZEN → ACTIVE`, `→ CLOSED`, with CLOSED terminal and a zero-balance rule for closing)
- **Transfers** — debit + credit in a single database transaction, with an insufficient-funds check and support for an `Idempotency-Key` header
- **Ledger** — every transfer writes **two entries** (DEBIT on the source, CREDIT on the target) sharing one reference ID, each snapshotting the balance after itself
- **Statements** — paged transaction history per account, newest first
- **Consistent errors** — every failure returns the same JSON error body, including field-level validation errors

## Tech stack

| Layer | Choice |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.3 (Web, Data JPA, Validation) |
| Local / test DB | H2 (in-memory, zero setup) |
| Production-style DB | Oracle (XE via Docker, `oracle` profile) |
| Tests | JUnit 5, Mockito, MockMvc |
| Build | Maven |
| Packaging | Docker (multi-stage) + Docker Compose |

## Run it

### Option 1 — Local, H2, zero setup (2 commands)

```bash
mvn spring-boot:run
# API is live at http://localhost:8080  (H2 console at /h2-console)
```

### Option 2 — Docker Compose with Oracle XE

```bash
docker compose up --build
# Starts Oracle XE and the app with the `oracle` profile on port 8080.
# First Oracle startup takes a few minutes.
```

> The compose file uses `gvenzl/oracle-xe`. If you prefer Postgres, swap the
> service image/driver — the JPA layer doesn't change, only the profile does.
> Oracle is the default here because it's the database this domain runs on.

## API

| Method | Endpoint | Description | Success |
|---|---|---|---|
| POST | `/api/accounts` | Create an account | 201 |
| GET | `/api/accounts/{id}` | Get one account | 200 |
| GET | `/api/accounts?page=0&size=20` | List accounts (paged) | 200 |
| PUT | `/api/accounts/{id}/status` | Activate / freeze / close | 200 |
| POST | `/api/transactions/transfer` | Transfer between accounts | 200 |
| GET | `/api/accounts/{id}/transactions?page=0&size=20` | Account statement (paged) | 200 |

### Create an account

```bash
curl -X POST http://localhost:8080/api/accounts \
  -H 'Content-Type: application/json' \
  -d '{"holderName":"Asha Rao","email":"asha@example.com","accountType":"SAVINGS","initialDeposit":5000.00}'
```

```json
{
  "id": 1,
  "accountNumber": "483920175611",
  "holderName": "Asha Rao",
  "email": "asha@example.com",
  "accountType": "SAVINGS",
  "balance": 5000.00,
  "status": "ACTIVE",
  "createdAt": "2026-12-06T13:10:00",
  "updatedAt": "2026-12-06T13:10:00"
}
```

### Transfer (with idempotency key)

```bash
curl -X POST http://localhost:8080/api/transactions/transfer \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: rent-dec-2026-001' \
  -d '{"fromAccountId":1,"toAccountId":2,"amount":300.00,"description":"rent"}'
```

```json
{
  "referenceId": "9f1c2b7e-3d4a-4c1e-9a2b-0123456789ab",
  "fromAccountId": 1,
  "toAccountId": 2,
  "amount": 300.00,
  "fromAccountBalanceAfter": 4700.00,
  "toAccountBalanceAfter": 800.00,
  "status": "COMPLETED",
  "createdAt": "2026-12-06T13:12:00"
}
```

Retry the exact same request with the same `Idempotency-Key` and you get this
same result back — the money does **not** move twice. Reuse the key with a
different amount or different accounts and you get `409 Conflict`.

### Statement

```bash
curl 'http://localhost:8080/api/accounts/1/transactions?size=5'
```

Each item shows `entryType` (DEBIT/CREDIT), `amount`, `balanceAfter`, and the
`referenceId` that pairs it with the other side of the transfer.

### Errors always look like this

```json
{
  "timestamp": "2026-12-06T13:15:00",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Insufficient funds on account id=1: balance=100.00, requested=500.00",
  "path": "/api/transactions/transfer"
}
```

Validation failures add a `fieldErrors` map. Status codes: `404` unknown
account, `422` insufficient funds, `409` invalid status transition or
idempotency conflict, `400` business-rule/validation errors.

## Design decisions

- **Ledger first, balance second.** The `transaction_entries` table is
  append-only and is the source of truth; `accounts.balance` is a summary of
  it. Two rows per transfer (DEBIT + CREDIT, one `referenceId`) means the
  books always balance and either side can be audited independently. Each row
  stores `balanceAfter`, so a statement never has to be recomputed.
- **Atomic transfers.** `TransferService.transfer()` is a single
  `@Transactional` unit: both balance updates and both ledger rows commit or
  roll back together. Accounts also carry a `@Version` column (optimistic
  locking) so concurrent transfers can't silently overwrite each other.
- **Idempotency.** Transfers accept an `Idempotency-Key` header. The key is
  stored on both ledger rows; a retry replays the original response from
  those rows instead of re-executing.
- **Money is `BigDecimal`, always** — precision 19, scale 2. Binary floating
  point cannot represent most decimal amounts exactly; that class of bug is
  designed out, not tested for.
- **Status transitions are explicit.** The allowed moves live in the
  `AccountStatus` enum itself (`ACTIVE→FROZEN/CLOSED`, `FROZEN→ACTIVE/CLOSED`,
  `CLOSED` terminal). An account can only be closed with a zero balance, so
  money can never be stranded in a closed account.
- **DTOs ≠ entities.** Controllers only speak records (`CreateAccountRequest`,
  `AccountResponse`, …); JPA entities never leave the service layer, so the
  API contract can evolve independently of the schema.
- **One error shape.** A single `@RestControllerAdvice` maps every exception
  to the same body, so API clients never parse framework defaults.

## Project structure

```
src/main/java/com/vinayak/bank/
├── BankingRestApiApplication.java
├── controller/     AccountController, TransactionController
├── service/        AccountService, TransferService
├── repository/     AccountRepository, TransactionEntryRepository
├── entity/         Account, TransactionEntry, AccountStatus, AccountType, EntryType
├── dto/            request/response records
└── exception/      domain exceptions, ErrorResponse, GlobalExceptionHandler
src/test/java/com/vinayak/bank/
├── service/        AccountServiceTest, TransferServiceTest (Mockito)
└── controller/     AccountControllerTest (MockMvc on H2)
docs/architecture.md
```

## Tests

```bash
mvn test
```

- `AccountServiceTest` — account creation, status-transition rules, close-with-balance rule
- `TransferServiceTest` — successful transfer writes both ledger entries; insufficient funds changes nothing; idempotent replay doesn't re-execute
- `AccountControllerTest` — MockMvc end-to-end: create (201), get (200), unknown account (404), validation errors (400 with field errors)

See [docs/architecture.md](docs/architecture.md) for the layered design, the
ledger model, and how this would scale.

## Author

**Vinayak Jha** — Staff Consultant, Oracle Financial Services Software.
Java backend · Oracle SQL/PLSQL · FLEXCUBE banking · L3 production support.
[LinkedIn](https://www.linkedin.com/in/vinayak-jha) · jhavinayak591@gmail.com
