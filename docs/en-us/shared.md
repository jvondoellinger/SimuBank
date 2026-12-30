# Shared module contracts

[Português (Brasil)](../shared.md) | **English (US)**

## Responsibility and dependencies

`shared` is a Maven module for common contracts. The Spring Boot application is in `application` and depends on `shared`. Contracts use Java and Reactor. The module also includes the reusable SendPulse SMTP adapter, with Spring Mail and SLF4J, plus Argon2id password hashing through Spring Security Crypto and Bouncy Castle. Contracts remain separate from the provider implementation, and shared has no dependency on business modules.

Contracts include five interfaces in the agreed order: `Command<T>`, `CommandHandler<T>`, `Query<T>`, `QueryHandler<T>`, and `BaseRepository<T, Id>`, plus read, write, command execution, and query execution exceptions. Shared email delivery adds `EmailSender`, `EmailMessage`, and `EmailDeliveryException`.

## Command and CommandHandler

Package: `com.jvond.simubank.shared.commands`.

```java
public interface Command<T> {
}

public interface CommandHandler<T> {
    Mono<T> handle(Command<T> command);
}
```

`T` is the result type. A command represents an intent to change business state. `Command` is a marker contract: each command's content belongs to the feature declaring it. The handler returns a reactive result and must not use `block()` or `subscribe()` to execute the operation.

Command execution failures are signaled with `CommandExecutionException`. Port failures and domain exceptions can retain their original types through the handler without mandatory wrapping.

## Query and QueryHandler

Package: `com.jvond.simubank.shared.queries`.

```java
public interface Query<T> {
}

public interface QueryHandler<T> {
    Mono<T> handle(Query<T> query);
}
```

`T` is also the result type. A query performs a read without changing business state. `Query` is a marker contract implemented within the respective features.

When there is no result, the handler returns `Mono.empty()`. A missing record is not a query error.

Handlers return `Mono<T>` at this stage. No additional `Flux<T>` handlers or nested publisher convention are introduced. Queries with multiple results will be modeled later.

## BaseRepository

Package: `com.jvond.simubank.shared.repositories`.

```java
public interface BaseRepository<T, Id> {
    Mono<T> save(T entity);
    Mono<T> findById(Id id);
    Flux<T> findAll();
    Mono<Boolean> existsById(Id id);
    Mono<Void> deleteById(Id id);
}
```

`T` represents the persisted type and `Id` its identifier type. Domain-specific ports can extend this contract; adapters implement those ports. There is no dependency on `ReactiveCrudRepository` or a database technology.

| Method | Semantics |
| --- | --- |
| `save` | Persists and emits the resulting entity, including values assigned during persistence. |
| `findById` | Emits the entity found; completes empty if it does not exist. |
| `findAll` | Emits available entities; can complete without elements and does not promise ordering. |
| `existsById` | Emits `true` or `false` for the specified identifier. |
| `deleteById` | Signals deletion completion; a nonexistent identifier also completes without a value. |

Failures propagate through the publisher's error signal. Implementations must preserve reactive execution; the signature alone does not make blocking access nonblocking.

## Repository, command, and query exceptions

Package: `com.jvond.simubank.shared.exceptions`. All four classes extend `RuntimeException` and provide constructors accepting a message or a message plus the original cause.

| Exception | When to use |
| --- | --- |
| `RepositoryReadException` | Technical failure in `findById`, `findAll`, or `existsById`, such as unavailable persistence during a read. |
| `RepositoryWriteException` | Technical failure in `save` or `deleteById`, such as failure to write or delete data. |
| `CommandExecutionException` | Command execution failure propagated by the handler's `Mono`. |
| `QueryExecutionException` | Query execution failure; absence of a result does not qualify. |

Adapters translate technical persistence failures into the corresponding read or write exception while preserving the cause. Port failures can retain their original types through a query handler; a `RepositoryReadException` does not need to be wrapped again in `QueryExecutionException`.

Exceptions are emitted through `onError`, for example with `Mono.error(...)`, `Flux.error(...)`, or selective translation using `onErrorMap(...)`. Do not add `throws` to interfaces to represent asynchronous errors. These classes and contracts do not translate failures automatically: concrete adapters and handlers will implement that behavior.

A missing record makes `findById` and the query handler complete with `Mono.empty()`, makes `findAll` complete with an empty stream, and makes `existsById` emit `false`. Deleting a nonexistent identifier also completes normally. There is no not-found exception or conversion of empty results into errors.

## Shared email delivery

`shared.email.EmailSender.send(EmailMessage)` returns `Mono<Void>`. `EmailMessage` requires recipient, subject, and body, and supports optional application and action URLs. Its contents are provider-independent and its string representation is redacted.

`shared.adapters.email.sendpulse.SendPulseEmailSender` implements the port using Spring Mail/Jakarta Mail and authenticated SMTP. `SendPulseProperties` contains validated settings in one immutable, redacted object; `SendPulseConfiguration` registers it, configures TLS and socket timeouts, and creates a bounded mail scheduler. Blocking SMTP runs outside reactive event-loop threads. Other modules do not import the provider implementation, and architecture tests preserve shared's independence from business modules.

`EmailDeliveryException` represents sanitized technical failure without raw SMTP details or cause. Completion means server acceptance, not inbox delivery. The user-specific `VerificationUserEmailSender` composes its code, text, and link before delegating to the shared port. Public verification URLs still use `USERS_PUBLIC_BASE_URL`.

See [SendPulse configuration and behavior](sendpulse.md) for required environment variables, TLS, worker limits, cancellation, and tests. This replaces SimpleMail; its old configuration and HTTP adapter are removed.

## Scope of this stage

- No handler or repository implementations.
- No automatic discovery, registration, or dispatch of commands and queries.
- No additional aggregate or event interfaces.
- Exceptions specific to handler registration and dispatch have not been specified and are not added at this stage.

## Password hashing

`shared.passwords.PasswordHasher` provides reactive hashing and verification through the `Argon2idPasswordHasher` adapter, a per-hash salt, and an environment-only pepper. `PasswordHashingProperties` centralizes costs and execution limits. See [Argon2id password hashing](password-hashing.md) for configuration, format, and secret lifecycle.

## Currency and payment types

`Money` stores minor units and a `java.util.Currency`. For SimuBank amounts in cents, use `Money.brl(1250)`. Pass `Money.BRL` to HTTP responses. JSON still exposes `"currency":"BRL"`. The Stripe adapter sends the lowercase currency code, and inbound events convert their code to a `Currency` before comparison.

`shared.payments` defines the value contracts used by schedules, payments, and statements. `PaymentMethod` includes `INTERNAL_TRANSFER`. `PaymentDirection` represents the direction of the entry. `PaymentStatus` identifies the state reported in events and history. Text columns and v1 events retain enum names. When adding a method or status to the payment domain, also update the shared contract and schedule mapping. `PaymentContractMappingTest` checks coverage.

`ActualPaymentMethod` holds the method code confirmed by the provider. Dynamic Checkout may return a code outside the set of requestable methods. Adapters convert this value to text when persisting, publishing an event, or generating an HTTP response, preserving `null` until confirmation.

## Build

From the root, `./mvnw clean verify`, or `.\mvnw.cmd clean verify` on Windows, compiles and verifies modules in dependency order. The project requires Java 21.

The build produces the `shared` library and the executable application JAR under `application/target/`. After building, start the application with `java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar`.

The documentation defines the agreed contracts. Implementation is delivered in a separate PR.

## Pagination

`shared.pagination.Pagination<T>` is an immutable page with `items`, zero-based `page`, and requested `size`. It copies the item list, requires valid bounds, and rejects more items than the requested size. It does not depend on Spring Data or expose a total-record count.
