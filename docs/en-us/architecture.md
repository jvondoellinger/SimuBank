# Initial architecture

[Português (Brasil)](../architecture.md) | **English (US)**

## Goal

SimuBank represents a simulated but functional banking system. The code organization should support banking operations with explicit business rules, replaceable integrations, and features grouped in their own packages.

This architecture evolves in stages. The users module uses PostgreSQL with Spring Data R2DBC and SLF4J + Log4j2 logging, as described in [Users persistence and logging](users-persistence.md). Cloud hosting, database, cache, SMTP, observability, messaging, orchestration, scheduling, and authentication choices are recorded in [Cloud providers and architecture](cloud-platform.md). Deployment and integrations will be implemented incrementally.

## Development structure

| Approach | Role in the project |
| --- | --- |
| DDD | Model the business through aggregates, entities, value objects, ports, and domain exceptions. |
| Ports and Adapters | Express integration needs through ports and implement them with adapters. |
| Vertical Slice | Keep a feature's endpoint, request, response, command, handler, and mappers together in its package. |
| Command Pattern | Represent an intent as a command and route it to the responsible handler. |

Commands represent changes; queries represent reads without changing business state. Both have their own contracts and handlers. This separation does not require separate read and write databases at this stage.

## Java formatting

Use tabs with a display width of four columns. Separate validation, data preparation, and return statements with blank lines when they represent distinct steps. Align operators vertically in long reactive chains.

With **four or more arguments**, start a new line after `(`, put each argument on its own line, and align the closing parenthesis with the start of the call. Apply the same rule to method and constructor parameters. Up to three items may stay on one line. List `record` components vertically.

```java
return new PaymentIntent(
    id,
    method,
    amount,
    expectedSuccess
);
```

Use braces for every `if`. Open the block on the condition line and place the body and closing brace on separate lines. In Java SQL strings and `.sql` files, start each clause on a new line and uppercase its keywords.

```java
if (active) {
    refresh();
}
```

```sql
SELECT *
FROM simubank.clients
WHERE id = :id
```

The `verify` job checks formatting on each PR before tests. The script adds braces and splits long lists. Correct SQL manually. The check covers queries and data manipulation statements. Preserve the checksums of previously applied Flyway migrations.

From the project root with JDK 21, run the script before the formatter. It uses the Java parser to count arguments per invocation, including nested calls. The [Eclipse JDT profile](../../.mvn/java-formatter.xml) applies indentation and preserves breaks with a target width of 120 columns.

```powershell
java scripts/BackendStyle.java
.\mvnw.cmd formatter:format
```

To check without rewriting files, run the following commands. On Linux or macOS, replace `.\mvnw.cmd` with `./mvnw`.

```powershell
java scripts/BackendStyle.java --check
.\mvnw.cmd formatter:validate "-Dformatter.cache.skip=true"
```

## Proposed organization

The build consists of a root aggregator POM, the Maven `shared` module for common contracts, the `apis/users` and `apis/authentication` business modules, and the Spring Boot application in `application`. The application depends on all three modules. Each business module depends only on shared among SimuBank modules, and shared has no internal dependencies.

`apis/` organizes business modules into directories and packages. `apis/users` owns the user identity aggregate and `apis/authentication` controls tokens and sessions. The proposed internal module structure is:

```text
apis/
└── apiExample/
    ├── application/
    │   ├── dispatch/
    │   ├── exceptionhandlers/
    │   ├── models/
    │   └── features/
    │       └── featureExample/
    │           ├── FeatureExampleEndpoint
    │           ├── FeatureExampleRequest
    │           ├── FeatureExampleResponse
    │           ├── FeatureExampleCommand
    │           ├── FeatureExampleHandler
    │           └── FeatureExampleMapper
    ├── domain/
    │   ├── aggregates/
    │   ├── entities/       # when needed
    │   ├── valueobjects/   # when needed
    │   ├── ports/
    │   ├── events/
    │   └── exceptions/
    ├── adapters/
    ├── background/         # proposal under evaluation
    └── configs/
```

Internal names illustrate responsibilities. They do not require unused classes or directories. Shared interfaces are in `com.jvond.simubank.shared`, organized into `commands`, `queries`, and `repositories`. Handler registration and dispatch are not implemented at this stage.

Each module's `application` package contains sibling `features`, `models`, `dispatch`, and `exceptionhandlers` packages. It coordinates use cases and their DTOs while the domain stays independent. This package is distinct from the `application` Maven module that bootstraps Spring Boot.

## Shared

The `shared` module contains the common contracts defined so far: `Command<T>`, `CommandHandler<T>`, `Query<T>`, `QueryHandler<T>`, and `BaseRepository<T, Id>`.

Reactive contracts depend on Reactor Core without depending on Spring WebFlux, Spring Data, or concrete adapters. Domains can specialize `BaseRepository` through their ports without exposing database details.

Shared exceptions are `RepositoryReadException`, `RepositoryWriteException`, `CommandExecutionException`, and `QueryExecutionException`, in `shared.exceptions`. They represent failures propagated through the reactive flow; a missing result is not a repository or query error. Other exceptions or interfaces are not added in advance. See [Shared contracts](shared.md) for signatures and responsibilities.

## Features

Each feature groups a use case's implementation: its endpoint, input and output contracts, command or query, handler, and mappers. Each operation has its own HTTP contracts; domain entities must not be exposed as requests or responses.

The endpoint maps input to a command or query and invokes the corresponding contract: `CommandHandler<T>` or `QueryHandler<T>`. A future dispatch implementation will route the operation to the feature-specific handler, which coordinates the use case through the domain and required ports. Business rules remain in the domain.

See [Feature flow](features.md) for details.

## Domain

The domain contains aggregates and their roots, entities when needed, value objects, exceptions, and business abstractions. The aggregate root protects its invariants and controls changes to entities within the aggregate.

Ports express business needs such as account persistence, user lookup, and payment processing. Their contracts belong in `domain/ports`; database, HTTP protocol, and provider details belong in adapters.

An abstraction should represent a concrete need. Not every class needs an interface.

Architecture tests prevent each domain from depending on other layers or another module's internal domain. Allowed exceptions are the `shared` module, Java types (including `Optional`), and reactive libraries. See [Domain dependency boundaries](domain-boundaries.md) for the rule's scope and execution.

### Modules by aggregate root

The initial project guideline is to organize one business module per aggregate root, such as user, account, or payment. This is a project choice for evaluation, not a universal DDD requirement.

The first module, `users`, represents access identity, separate from a banking customer. Its lifecycle and 30-day scheduled deletion rule are described in [Users module core](users.md).

Each module owns its model and rules. No business module depends on another business module in any layer. Integration uses shared contracts or events. The application assembles modules through dependency injection.

**Spring Modulith** verifies the explicitly declared Users, Authentication, and Shared logical modules. Maven Enforcer and ArchUnit prevent direct dependencies between business modules. `shared` is a Maven contract module, not a business aggregate or feature.

Events published between modules need their own contracts. Publishing an event alone does not guarantee durable delivery or processing. Event persistence, transactions, retries, idempotency, and failure handling will be detailed later, considering the reactive flow.

References: [Spring Modulith](https://spring.io/projects/spring-modulith/), [module fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html), and [events](https://docs.spring.io/spring-modulith/reference/events.html).

## Adapters

`adapters/` contains port implementations: database access, payment providers, external services, and other integrations.

An adapter maps external models to internal contracts and translates technical failures when necessary. The domain does not depend on these implementations.

Technical logging can use application infrastructure directly. When the business requires a meaningful record, such as an operation audit, that need can be expressed through a port and implemented by an adapter. Every technical log does not need a domain port.

## Background — proposal under evaluation

The proposal reserves `background/` for entry points running outside HTTP requests: scheduled tasks, message consumers, and event listeners.

These components translate incoming triggers and invoke a use case, potentially dispatching a command. Business rules remain in the domain.

To avoid overlap with `adapters/`, the proposed convention is:

- `background/`: entry points and coordination of background execution.
- `adapters/`: port implementations and integration details for external systems, including broker publishing when a port exists for it.

A consumer is also conceptually an inbound adapter. The `background/` package is an organizational choice that makes these entry points visible. Whether Modulith listeners and broker consumers should share this package remains under evaluation.

## Configs

`configs/` groups module configuration used by more than one package: bean composition, custom scopes, integration configuration, and caching proxies, for example.

Configuration used only by one feature or adapter can remain next to its consumer. `configs/` does not contain business rules or serve as a generic utility package.

## Dependency direction

```mermaid
flowchart LR
    Endpoint[Feature endpoint] --> Dispatcher[CommandHandler or QueryHandler: future dispatch]
    Dispatcher --> Handler[Feature handler]
    Handler --> Domain[Domain and ports]
    Adapter[Adapters] -. implement .-> Domain
    Background[Background] --> Dispatcher
    Configs[Configs] -. wires implementations .-> Adapter
    Handler --> Shared[Shared contracts]
    Domain --> Shared
```

Features coordinate use cases. The domain defines rules and integration contracts. Adapters implement those contracts, and configuration connects the implementations to the application.

## Items for future review

- Physical organization of business modules and their mapping to aggregates.
- Implementation, registration, and validation of command and query handlers.
- Support for queries with multiple results in handlers; the current return type is `Mono<T>`.
- Future registration and dispatch exceptions, if needed.
- Public contracts and events between modules.
- Final convention for `background/`.
- Reactive transactions, persistence, events, failures, and observability.

## Reactive repositories

In `accounts`, `clients`, `payments`, and `statements`, the adapter implements the domain port and converts persistence records. The `R2dbc*Repository` interfaces own the queries in `adapters/persistence/r2dbc`. The `R2dbc*Adapter` adapters and persistence records share this package. Application repositories live in `events/r2dbc` and `identity/r2dbc`. Prefer inherited or derived Spring Data R2DBC methods for lookups, counts, existence checks, and deletes. For a client with an application-assigned UUID, `R2dbcEntityTemplate.insert` generates the INSERT without treating the key as an existing entity.

Use `@Query` for joins, conditional operations, JSONB, explicitly ordered pages, and locks. Use `@Modifying` when a write only needs a count or completion. With `RETURNING`, map the returned rows. The outbox follows the same separation. The lifecycle advisory lock uses `DatabaseClient` in a dedicated repository because it does not represent an entity.

Repositories participate in the use case's reactive transaction. Business rules remain independent of Spring Data. JPA and JDBC block the calling thread and do not automatically participate in the R2DBC transaction. Flyway continues to use JDBC at startup.
