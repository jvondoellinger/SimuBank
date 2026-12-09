# Shared module contracts

[Português (Brasil)](../shared.md) | **English (US)**

## Responsibility and dependencies

`shared` is a Maven module for common contracts. The Spring Boot application is in `application` and depends on `shared`. Contracts use Java and Reactor. The module also includes the reusable SimpleMail adapter, with Spring WebClient and SLF4J, plus Argon2id password hashing through Spring Security Crypto and Bouncy Castle. Contracts remain separate from the provider implementation, and shared has no dependency on business modules.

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

`shared.email.EmailSender` is the generic port consumed by any module:

```java
public interface EmailSender {
    Mono<Void> send(EmailMessage message);
}
```

`EmailMessage` contains `recipient`, `subject`, and `body`, with optional `applicationUrl`, `actionText`, and `actionUrl`. The three-argument constructor supports messages without an action. Action text and URL must be supplied together. The model knows nothing about users, verification codes, or the provider. It validates required fields, rejects control characters in headers and credentials in URLs; its `toString()` representation redacts the contents.

`shared.configs.SimpleMailProperties` groups the endpoint, API key, sender, development mode, and timeout into one immutable object bound with `@ConfigurationProperties("shared.email.simplemail")`. `SimpleMailConfiguration` registers it with Spring. The adapter constructor receives only `WebClient.Builder` and `SimpleMailProperties`; it does not bind individual properties. Validation occurs when the configuration object is created, and its `toString()` hides all values. Environment variable names and required credentials remain unchanged.

The implementation is explicitly `shared.adapters.email.simplemail.SimpleMailEmailSender`. It maps messages to the SimpleMail HTTP contract, performs reactive delivery, and keeps authentication, timeout, failure translation, and logging in shared. It depends on neither `apis.users` nor any other business module. An architecture test prevents dependencies from shared to `apis`.

`shared.exceptions.EmailDeliveryException` represents technical delivery failure and contains neither provider response content nor a raw provider cause. `Mono<Void>` completes when the provider accepts the request; this does not confirm inbox delivery. Other modules do not import the SimpleMail implementation.

Properties are `shared.email.simplemail.endpoint`, `api-key`, `sender`, `dev-mode`, and `timeout`, configured through `SIMPLEMAIL_API_URL`, `SIMPLEMAIL_API_KEY`, `SIMPLEMAIL_SENDER_EMAIL`, `SIMPLEMAIL_DEV_MODE`, and `SIMPLEMAIL_TIMEOUT`. Endpoint, key, and sender remain required without defaults. They are not written to logs or the repository. See [SimpleMail configuration and behavior](users-features.md#simplemail-and-environment-variables).

In users, `VerificationUserEmailSender` implements the specific `UserEmailSender` port, composes the code/text/link, and delegates an `EmailMessage` to the generic `EmailSender` port. The public verification URL remains under `users.verification.public-base-url`, supplied through `USERS_PUBLIC_BASE_URL`. Other modules can send their own messages without knowing the verification workflow.

## Scope of this stage

- No handler or repository implementations.
- No automatic discovery, registration, or dispatch of commands and queries.
- No additional aggregate or event interfaces.
- Exceptions specific to handler registration and dispatch have not been specified and are not added at this stage.

## Password hashing

`shared.passwords.PasswordHasher` provides reactive hashing and verification through the `Argon2idPasswordHasher` adapter, a per-hash salt, and an environment-only pepper. `PasswordHashingProperties` centralizes costs and execution limits. See [Argon2id password hashing](password-hashing.md) for configuration, format, and secret lifecycle.

## Build

From the root, `./mvnw clean verify`, or `.\mvnw.cmd clean verify` on Windows, compiles and verifies modules in dependency order. The project requires Java 21.

The build produces the `shared` library and the executable application JAR under `application/target/`. After building, start the application with `java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar`.

The documentation defines the agreed contracts. Implementation is delivered in a separate PR.

## Pagination

`shared.pagination.Pagination<T>` is an immutable page with `items`, zero-based `page`, and requested `size`. It copies the item list, requires valid bounds, and rejects more items than the requested size. It does not depend on Spring Data or expose a total-record count.
