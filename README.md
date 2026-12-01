# Wallet API (Spring Boot + MySQL)

Accounts hold a balance in **paise** (`long`, never floating point). Create an account, deposit,
transfer between two accounts, read a balance. A transfer can never take a balance below zero.

## Run
Needs Java 17+, Maven, Docker.
```
docker compose up -d          # MySQL 8.4 on :3306
mvn spring-boot:run           # API on :8080 (Flyway creates the tables)
mvn test                      # integration tests (Testcontainers starts its own MySQL; Docker must be running)
```

## API
| Method | Path | Body | Result |
|---|---|---|---|
| POST | `/api/v1/accounts` | `{"owner":"Asish"}` | 201 `{id, owner, balance}` |
| GET | `/api/v1/accounts/{id}` | | 200 balance in paise |
| POST | `/api/v1/accounts/{id}/deposits` | `{"amount":5000}` | 201 |
| POST | `/api/v1/transfers` | `{"from":"<id>","to":"<id>","amount":2500}` | 201, or 422 `insufficient_funds` |

Deposits and transfers take an optional `Idempotency-Key` header. Same key + same request replays the
first response; same key + different request returns 409. Errors are RFC 7807 JSON with a `code` field.

```
curl -s -XPOST localhost:8080/api/v1/accounts -H 'Content-Type: application/json' -d '{"owner":"Asish"}'
```

## Layout
```
controller/   HTTP only: validation, status codes, headers. No business logic.
service/      AccountService, TransferService (the rules), IdempotentExecutor (transaction + idempotency)
repository/   Spring Data JPA interfaces (AccountRepository has the SELECT ... FOR UPDATE lock)
entity/       Account (credit/debit enforce the rules), LedgerEntry, IdempotencyRecord
dto/          request/response records
exception/    domain exceptions + GlobalExceptionHandler
db/migration  Flyway SQL; the schema lives here, Hibernate does not generate it
```

## Why it stays correct
- **One transaction per operation.** Debit, credit, ledger row and idempotency row commit together or not at all.
- **Row locks, fixed order.** Both accounts are locked with `SELECT ... FOR UPDATE`, sorted by id, so concurrent
  transfers are serialised per account and opposite-direction transfers cannot deadlock.
- **Three layers against negative balances:** the `Account.debit()` check, the lock that makes the check safe, and a
  `CHECK (balance >= 0)` in MySQL.
- **Idempotency in the same transaction** as the money movement. If two identical requests race, the loser hits the
  primary key, rolls back fully, and is replayed from the winner's stored response.
- **Strict input.** `1.5` and `"100"` are rejected as amounts (Jackson coercion is off), not silently converted.

## Tests
`TransferServiceTest`: transfer works, transfer refused, idempotent replay, key reused with a different request,
and 8 threads x 50 random transfers checking no balance goes negative and total money is unchanged.
`WalletApiTest`: the same flows over HTTP, plus 400 and 404 cases.

## Technology Stack

- Java 17
- Spring Boot 3
- Spring Data JPA
- Spring Web
- Spring Validation
- MySQL 8.4
- Flyway Migration
- Maven
- JUnit 5
- Testcontainers
- Docker
  
## Example Workflow

1. Create an account for Asish.
2. Create an account for Bubun.
3. Deposit 10000 paise into Asish's account.
4. Transfer 2500 paise from Asish to Bubun.
5. Check both account balances.

Expected result:

- Asish: 7500 paise
- Bubun: 2500 paise



## One thing I'd change
Idempotency keys are stored forever and are global, not per client. I'd scope them per caller and expire them after
a day or so. I'd also add `GET /accounts/{id}/transactions` over the ledger table that already exists.
