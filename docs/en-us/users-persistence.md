# Users module persistence and logging

[Português (Brasil)](../users-persistence.md) | **English (US)**

## Structure

The `users` module uses MySQL 8.4 and Spring Data JPA. The database choice supports the project's SQL structure. The domain remains independent of JPA, Spring, and logging.

```text
apis/users/src/main/
├── java/com/jvond/simubank/apis/users/
│   ├── adapters/persistence/
│   │   ├── JpaUserAdapter.java
│   │   └── jpa/
│   │       ├── UserJpaEntity.java
│   │       ├── UserJpaMapper.java
│   │       └── JpaUserRepository.java
│   ├── configs/UsersPersistenceConfiguration.java
│   └── domain/aggregates/UserState.java
└── resources/db/migration/users/V1__create_users.sql
```

`JpaUserAdapter` belongs in `adapters.persistence` and implements the `UserRepository` port. It maps models, delegates operations to JPA, and handles the reactive contract, logging, and failure translation. It does not implement SQL or `EntityManager` queries. The `jpa` subpackage groups the entity, mapper, and Spring Data interface used by the adapter.

`JpaUserRepository` extends `JpaRepository<UserJpaEntity, UUID>`. This interface and the conversion methods in `UserJpaMapper` are public so the adapter in the parent package can use them. They remain persistence details; use cases should consume the domain port rather than the JPA repository directly.

## JPA delegation

| Domain port | JPA operation |
| --- | --- |
| `save` | Inherited `saveAndFlush`. |
| `findById` | Inherited `findById`. |
| `findAll` | Inherited `findAll`. |
| `existsById` | Inherited `existsById`. |
| `findByEmail` | Derived signature `findByEmail(String)`. |
| `existsByEmail` | Derived signature `existsByEmail(String)`. |
| `findByStatus` | Derived signature `findByStatus(UserStatus)`. |
| `findDueForDeletion` | Derived signature `findByStatusAndDeletionScheduledAtLessThanEqual`. |
| `deleteById` | Rejected with `ImmediateUserDeletionException` without calling JPA. |

Scheduled-deletion queries always filter by `DELETION_SCHEDULED` and the deadline. Missing results complete empty; existence checks emit `false`. Neither case is an error.

`saveAndFlush` exposes write failures before emitting success. Spring Data manages the transaction; the result is emitted after the transactional call returns. The adapter does not apply `@Transactional` to a method that merely returns `Mono`.

## Blocking JPA and the reactive contract

JPA/JDBC is blocking. Each operation is deferred until subscription and runs through `Mono.fromCallable(...).subscribeOn(...)` on a dedicated bounded elastic scheduler named `users-jpa`.

`UsersPersistenceConfiguration` limits threads and queue size. Defaults are 10 threads, matching the default Hikari pool size, and 1,000 queued tasks per thread. Scheduler saturation propagates as failure rather than empty success.

Methods returning `Flux` retrieve a JPA list on the worker and then emit its elements. This is not database streaming. `findPage` and the deletion batch use Spring Data pagination to limit reads. Production code contains no manual `block()` or `subscribe()` calls.

## Persisted state and concurrency

`UserJpaEntity` stores identity, canonical email, display name, status, timestamps, states preceding a block and deletion schedule, and an optimistic locking version.

The aggregate provides `snapshot()` and `restore(UserState)`. `UserState` validates reconstructed data, including the full 90-day delay, block history, consistent timestamps, and a nonnegative version. Restoration does not execute `activate`, `block`, or `scheduleDeletion` or reset timestamps.

An `@Version` column prevents a stale copy from overwriting another saved change. The domain carries the version as data without importing JPA annotations. Use the user emitted by `save`, since it contains the updated version.

The database stores UTC timestamps with microsecond precision (`DATETIME(6)`). The mapper normalizes all timestamps to this precision; the persisted delay remains 90 days relative to the persisted request. Scheduled-deletion query cutoffs are also truncated to microseconds to prevent rounding beyond the requested cutoff.

## Schema

Flyway executes `V1__create_users.sql`; Hibernate only validates the schema (`ddl-auto=validate`). The `users` table has binary UUIDs, a unique email constraint, status-value checks, basic timestamp consistency, and an index on `(status, deletion_scheduled_at)`.

The database enforces uniqueness even for concurrent requests. The adapter translates read failures into `RepositoryReadException` and write failures into `RepositoryWriteException`, preserving their causes. Immediate deletion rejection retains the domain exception.

The [features layer](users-features.md) adds email confirmation and a physical deletion webhook. Migration `V2__create_user_email_verifications.sql` stores versioned verification challenges with an `ON DELETE CASCADE` foreign key.

## Logging

The logging API is SLF4J and the backend is Log4j2. The default Logback starter is excluded from relevant dependency paths. Application configuration is in `application/src/main/resources/log4j2-spring.xml`, with console output and UTC timestamps.

Each subscription receives a new `operationId`, shared by all logs for that attempt:

| Event | Level | Meaning |
| --- | --- | --- |
| `started` | INFO | Subscription started an attempt before work is queued. |
| `completed` | INFO | Operation completed with a result; includes count and duration. |
| `not_found` | INFO | Empty query or existence `false`; includes zero count. |
| `failed` | ERROR | Execution failure; includes exception type and duration. |
| `rejected` | WARN | Direct deletion attempt without database access. |
| `cancelled` | WARN | Subscription was canceled; in-flight JDBC work may still complete. |

Names, emails, passwords, complete entities, and raw database exception messages are not logged. Errors preserve their causes in the returned exception object, but adapter logs record only the exception type. Hibernate JDBC bind and error loggers that may expose values are disabled in the supplied configuration.

Cancellation does not guarantee JDBC rollback: an initiated write may complete after subscription cancellation. A `Flux` emits the list after the complete JPA read, and its completion log refers to that database read.

## Run locally

Copy `.env.example` to `.env` and supply the required database username and passwords. Git ignores `.env`. With Docker available:

```powershell
docker compose --env-file .env up -d mysql
```

Compose uses `.env` for the container but does not export those variables to the Java process. In the session starting the application, supply the database username/password and all required [SimpleMail variables](users-features.md) through environment variables:

```powershell
.\mvnw.cmd package '-DskipTests' '-DskipITs'
java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar
```

| Variable | Default or usage |
| --- | --- |
| `MYSQL_HOST` | `localhost`. |
| `MYSQL_PORT` | `3306`. |
| `MYSQL_DATABASE` | `simubank`. |
| `MYSQL_USERNAME` | Required, no default. |
| `MYSQL_PASSWORD` | Set the application user's password. |
| `MYSQL_ROOT_PASSWORD` | Used only by Compose to create the database. |
| `MYSQL_URL` | Optional; overrides the JDBC URL built from host, port, and database. |
| `MYSQL_POOL_SIZE` | `10`; also sets persistence scheduler concurrency. |

Compose MySQL uses a named data volume and exposes the port only on `127.0.0.1`. Changing initialization credentials in `.env` does not modify users already created in an existing volume.

## Verification

```powershell
.\mvnw.cmd clean verify
```

Docker must be running. Testcontainers creates isolated MySQL 8.4 databases on dynamic ports; tests do not use the Compose volume or application credentials.

Unit tests cover delegation, execution outside reactive threads, logs, normal absence, failures, cancellation, deletion protection, and state mapping. MySQL tests cover migrations, queries, uniqueness, optimistic locking, and aggregate history. The application test verifies auto-configuration, migration, port injection, and the SLF4J-to-Log4j2 binding, also using real MySQL. Architecture tests continue to enforce domain isolation.

References: [Spring Data JPA](https://docs.spring.io/spring-data/jpa/reference/), [Reactor and blocking calls](https://projectreactor.io/docs/core/release/reference/faq.html#faq.wrap-blocking), [Spring Boot logging](https://docs.spring.io/spring-boot/how-to/logging.html), and [Testcontainers MySQL](https://java.testcontainers.org/modules/databases/mysql/).

See [SimpleMail configuration and the deletion webhook](users-features.md) for the required verification secret, environment-only credentials, and bounded processing.

## Password credential persistence

Migration `V3__add_user_passwords.sql` adds nullable encoded credentials and their timestamp for existing-record compatibility. New registration features hash before saving; JPA stores only the encoded value. Mapping preserves it across lifecycle changes, and optimistic locking prevents stale password replacement. See [User passwords](users-passwords.md).
