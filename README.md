# Concurrent Balance Service

## Overview

An in-memory implementation of the Mofid concurrent balance challenge. It provides credit, debit, transfer, and balance lookup for existing accounts while protecting consistency under concurrent and duplicate requests.

The project uses Java 21, Spring Boot 4.2, Maven, and JUnit 5. The challenge requires a service interface, so no HTTP API is included. Accounts are created through `AccountRepository`; account lifecycle is outside `BalanceService`.

## Design

- `DefaultBalanceService` validates requests and coordinates locking and idempotency.
- `Account` owns its balance and a `ReentrantLock`.
- `InMemoryAccountRepository` stores accounts in a `ConcurrentHashMap`.
- `IdempotencyManager` stores the request and shared result for each transaction ID.

### Concurrency and consistency

Each account has its own lock, allowing unrelated accounts to be processed concurrently. Balance reads and compound read-check-write operations use the same lock, preventing lost updates and concurrent overdrafts.

Transfers lock both accounts in ascending account-ID order. This fixed order prevents deadlock, including opposite-direction transfers. While both locks are held, the service validates the source balance and destination overflow, calculates both results, and only then updates either account. Expected failures therefore cannot leave a partial transfer. Same-account transfers are rejected with InvalidTransferException to expose potential caller errors rather than silently accepting a no-op.

The implementation preserves these invariants:

- Successful debit and transfer operations never produce a negative balance.
- A transfer debits and credits the same amount.
- Balance changes occur only while the relevant account lock is held.
- Credit and transfer reject `long` overflow.

Separate `getBalance` calls are individually consistent but do not form an atomic multi-account snapshot.

### Idempotency

`transactionId` is a global idempotency key. `ConcurrentHashMap#putIfAbsent` selects one thread to execute a request without a check-then-insert race. Identical concurrent duplicates wait on a shared `CompletableFuture` and receive the same result. Reusing the ID for a different request raises `IdempotencyConflictException`.

Once an operation is registered, both success and failure are retained, so retrying the same request does not execute it again. Basic input validation runs before registration and is not stored. These guarantees apply only to one running JVM; they are not distributed exactly-once semantics and do not survive restart.

### Validation and failures

- Amounts must be positive (`InvalidAmountException`).
- Account and transaction IDs must be non-blank (`IllegalArgumentException`).
- Referenced accounts must exist (`AccountNotFoundException`).
- Source funds must be sufficient (`InsufficientBalanceException`).
- Resulting balances must fit in `long` (`BalanceOverflowException`).
- A transaction ID cannot represent two requests (`IdempotencyConflictException`).

Locks are released in `finally` blocks. Duplicate callers have no timeout while the original request is in progress; if its executor never completes, they continue waiting.

## Technology choices and limitations

In-memory storage keeps the concurrency rules visible and requires no external infrastructure. A database would add durability and cross-instance transactions; Redis could share idempotency state; Kafka could support event-driven integration. None is needed for the requested single-process scope, and each would introduce consistency and operational decisions that are not implemented here.

Current limitations:

- Account and idempotency data is lost on restart.
- Locks and state are limited to one JVM; distributed concurrency is unsupported.
- The idempotency store grows without a retention policy.
- In-progress operations have no timeout, cancellation, or recovery mechanism.
- There is no persistence, HTTP API, authentication, audit log, or monitoring.
- Amounts use `long`; a production system must define currency and its smallest unit.

Operations on separate accounts can run concurrently; operations on the same account serialize. Transfers contend on both accounts, and map lookup is expected constant time.

## Tests

The suite covers validation and boundaries, overflow, credit/debit/transfer behavior, lost-update and overdraft prevention, mixed concurrent operations, duplicate and conflicting requests, failed-request replay, transfer consistency, and opposite-direction transfers without deadlock.

Concurrency tests use `CountDownLatch` to increase overlap and timeouts to detect blocking or deadlock.

## Build and run

JDK 21 is required. No external service or configuration is needed.

```bash
./mvnw clean test
./mvnw spring-boot:run
```

The application starts a Spring context but exposes no network endpoint.

## Production direction

A multi-instance version should use durable transactional storage for balances and idempotency records, with a unique transaction-ID constraint, atomic or consistently locked balance updates, retention and recovery policies, and operational metrics and tracing. Redis, Kafka, or an API adapter should be added only when their ownership and failure semantics are defined.
