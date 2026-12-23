# PostgreSQL/R2DBC persistence and Supabase

[Português (Brasil)](../users-persistence.md) | **English (US)**

## Structure

The users module uses PostgreSQL with Spring Data R2DBC. Adapters remain in `adapters.persistence`; persistence entities, mappers, Spring Data repositories, and transactions belong in `adapters.persistence.r2dbc`. Domain ports remain independent of these implementations.

- `R2dbcUserAdapter` implements `UserRepository` and `UserDeletionRepository`.
- `R2dbcEmailVerificationAdapter` implements `EmailVerificationRepository`.
- `R2dbcUserRepository` and `R2dbcEmailVerificationRepository` extend `R2dbcRepository`.
- `UserR2dbcMapper` and `EmailVerificationR2dbcMapper` map snapshots and persistence entities.
- `UserVerificationR2dbcTransactions` composes operations with `TransactionalOperator`.
- `PersistenceOperations` logs outcomes and translates technical failures.

Standard operations delegate to Spring Data. Special queries belong in repository interfaces: ordered pagination, due batches, locking, and conditional deletion. Adapters and features contain no SQL.

## Reactive flow

The `r2dbc-postgresql` driver performs nonblocking I/O. Operations are deferred until subscription, without `Mono.fromCallable`, a persistence scheduler, or JDBC wrappers. Multiple-result queries return `Flux`; the page feature collects only the query-limited items and returns `Pagination<User>`.

Production code does not call `block()` or manually `subscribe()`. Flyway uses JDBC only at startup for migrations. JPA, Hibernate, and Hikari do not participate in requests.

## Concurrency and transactions

Persistence entities use Spring Data `@Version`. A null version identifies a new record even with an application-assigned UUID. Stale updates fail instead of recreating deleted rows. Use the aggregate emitted by `save`, which contains its updated version.

Saving an email challenge opens a transaction, locks its user with `SELECT ... FOR UPDATE`, checks the version read by the use case, and saves the independently versioned challenge. Activation and challenge consumption share a reactive transaction. Failure of either write rolls back both, including stale challenge versions.

Physical deletion uses a single `DELETE` conditional on UUID, version, `DELETION_SCHEDULED`, and elapsed deadline. Concurrent changes or cancellation make a candidate ineligible. The foreign key deletes challenges through `ON DELETE CASCADE`. `deleteById` still rejects immediate deletion.

Pagination uses `ORDER BY created_at, id`, `LIMIT`, and `OFFSET`. Offsets are calculated as `long` to avoid integer overflow. Due batches are ordered by deadline and UUID. Composite indexes support page ordering, status-filtered pages, and due deletion batches; email uniqueness has its own index.

Password recovery uses the `PasswordRecoveryRepository` port and `R2dbcPasswordRecoveryAdapter`. Selecting the user by email acquires a PostgreSQL row lock within a transaction to serialize issuance, attempts, and consumption across instances. Consumption and password replacement are atomic and use record versions. Recovery counters are independent of registration confirmation and user status.

## Migrations and existing data

Flyway uses `classpath:db/migration/postgresql/users` and the `simubank` schema. PostgreSQL baseline `V1__create_users_and_email_verifications.sql` creates users, challenges, optional credentials, constraints, and indexes. UUIDs are native; timestamps use `TIMESTAMP(6) WITH TIME ZONE`. Mappers truncate instants to microseconds, preserving the delay relative to the stored request. Migration `V2__shorten_user_deletion_delay.sql` recalculates previous 90-day schedules to 30 full days (720 hours) from the original request and increments the version of changed records.

Migration `V3__create_user_password_recoveries.sql` creates `user_password_recoveries` with one row per user, challenge digest, account version, one-hour window, counters, and timestamps. Its foreign key uses `ON DELETE CASCADE`, removing recovery data with the user.

Existing MySQL migrations remain as history in a separate directory and are not executed. This baseline provisions a new PostgreSQL database. It neither transfers MySQL records nor transforms existing PostgreSQL tables in another schema. Existing data requires a separate data migration validating UUIDs, timestamps, versions, and hashes. The previous MySQL volume is not removed.

`simubank` is separate from the `public` schema normally exposed through the Supabase Data API. Do not expose it or grant `anon`/`authenticated` access for this backend integration. If tables are later exposed through the Data API, define privileges and RLS for that access model.

## Configuration

| Variable | Purpose |
| --- | --- |
| `DB_R2DBC_URL` | Reactive URL; local default `r2dbc:postgresql://localhost:5432/simubank`. |
| `DB_JDBC_URL` | JDBC URL for the same database, used only by Flyway; local default `jdbc:postgresql://localhost:5432/simubank`. |
| `DB_USERNAME`, `DB_PASSWORD` | Required credentials without sensitive defaults. |
| `DB_POOL_SIZE` | Maximum R2DBC pool size, default 5; initial size 0. |
| `DB_MIGRATION_USERNAME`, `DB_MIGRATION_PASSWORD` | Optional separate migration credentials; default to the database credentials above. |
| `DB_DATABASE`, `DB_PORT` | Compose initialization and local port; defaults `simubank` and `5432`. |

Keep credentials outside URLs. `.env.example` contains placeholders and local settings only. Compose reads `.env`; Java must receive variables through its environment or IDE configuration. Spring Boot does not automatically load `.env`.

```powershell
docker compose --env-file .env up -d postgres
.\mvnw.cmd -pl application -am package -DskipTests
java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar
```

## Connect to Supabase

Open **Connect** in the project dashboard and copy its connection settings. Use a direct connection for a persistent backend with IPv6, or the **Session mode** pooler for IPv4. Pooler hosts and usernames are project-specific; copy them from the dashboard.

Set `DB_R2DBC_URL` to `r2dbc:postgresql://<host>:5432/postgres?sslMode=VERIFY_FULL` and `DB_JDBC_URL` to `jdbc:postgresql://<host>:5432/postgres?sslmode=verify-full`. Configure credentials separately. The migration endpoint must support full sessions; prefer direct connections, or Session mode when IPv4 is required. Do not use the Transaction mode pooler with this configuration: driver defaults use prepared statements and migrations need session semantics.

The migration identity needs permission to create the schema and its objects; the runtime identity needs access to its tables. A separate runtime role can receive only required privileges. Connections use PostgreSQL credentials rather than Data API keys and do not integrate Supabase Auth. SimuBank users remain the project's domain aggregate.

Hosted integration requires your project's connection settings. This PR tests real local PostgreSQL through Testcontainers and does not access or modify a Supabase project.


For `VERIFY_FULL`, download the official CA certificate from **Database Settings → SSL Configuration → Download Certificate**. Append `sslRootCert=<absolute-PEM-path>` to the R2DBC URL query and `sslrootcert=<absolute-PEM-path>` to JDBC. On Windows, use `/` separators and URL-encode spaces. JDBC looks for a local root certificate by default; `verify-full` alone does not provide that file. Keep CA and hostname verification enabled.

## Logs and failures

SLF4J + Log4j2 record start, success, absence, rejection, failure, and cancellation with operation, correlation ID, and duration. Streaming reads count emitted elements without buffering the complete query. Absence is normal. Technical errors become `RepositoryReadException` or `RepositoryWriteException`, preserving their cause; immediate deletion preserves its domain exception.

Logs omit emails, names, codes, hashes, passwords, complete entities, and raw database messages. Driver and SQL client loggers that could expose values are disabled. HTTP error handling maps PostgreSQL unique violations (SQLSTATE `23505`) and optimistic locking to `409`, without exposing SQL details.

Cancellation propagates to the driver and is logged; it does not promise to undo an autocommit statement already completed by the database. Composed operations use reactive transactions for atomicity.

## Validation

Run `.\mvnw.cmd clean verify` with Java 21 and Docker. Tests use isolated PostgreSQL 17 with no real credentials or local data volume. They cover mapping, reactive execution, delegation, sanitized logs, failures, cancellation, uniqueness, stale versions, pagination, activation rollback, concurrent deletion, and cascading. HTTP features and domain boundaries remain tested.

References: [Spring Data R2DBC](https://docs.spring.io/spring-data/relational/reference/r2dbc.html), [PostgreSQL driver](https://github.com/pgjdbc/r2dbc-postgresql), [Supabase connections](https://supabase.com/docs/guides/database/connecting-to-postgres).
