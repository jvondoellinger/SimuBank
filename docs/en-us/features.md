# Feature flow

[Português (Brasil)](../features.md) | **English (US)**

## Responsibility

A feature represents an API capability and keeps its endpoint, request, response, command or query, handler, and mappers together. The handler coordinates the use case; aggregates and other domain components enforce business rules.

## HTTP and command flow

```mermaid
sequenceDiagram
    participant Client as HTTP client
    participant Endpoint as Feature endpoint
    participant Mapper as Feature mappers
    participant Dispatcher as CommandHandler (dispatch)
    participant Handler as Specific handler
    participant Domain as Domain and ports
    Client->>Endpoint: Operation request
    Endpoint->>Mapper: Map request to command
    Mapper-->>Endpoint: Command<T>
    Endpoint->>Dispatcher: Dispatch command
    Dispatcher->>Handler: Route by command type
    Handler->>Domain: Enforce rules and access ports
    Domain-->>Handler: Result
    Handler-->>Dispatcher: Result publisher
    Dispatcher-->>Endpoint: Result publisher
    Endpoint->>Mapper: map/flatMap to response
    Endpoint-->>Client: Mono<Response> or Flux<Response>
```

The diagram shows the logical chain. Reactor executes reactive work upon subscription; dispatch must not subscribe manually to execute a command.

## Contracts and names

| Element | Responsibility |
| --- | --- |
| Request | Endpoint-specific input contract with format validation. |
| Command<T> | Intent to execute, associated with result type `T`, without HTTP details. |
| CommandHandler<T> | Contract `Mono<T> handle(Command<T> command)`; dispatch implementation will be defined later. |
| Query<T> | Read associated with result type `T`, without changing business state. |
| QueryHandler<T> | Contract `Mono<T> handle(Query<T> query)`; dispatch implementation will be defined later. |
| Feature handler | Specific implementation handling a command type and coordinating the use case. |
| Command or query result | Use case output before mapping to the HTTP contract. |
| Response | Endpoint-specific output contract. |
| Mappers | Explicit conversions between request, command, result, and response. |

`CommandHandler<T>` and `QueryHandler<T>` belong to `shared`. The proposal retains dispatch to specific handlers within features. The interfaces define input and output but do not implement discovery, registration, or routing. No additional dispatch contract is introduced at this stage.

`T` represents the logical result of a command or query. Handlers return `Mono<T>`, as initially agreed. Direct `Flux<T>` support in handlers will be defined later; `Mono<T>` must not be treated as equivalent to a stream of multiple results.

The future registry must assign exactly one responsible handler to each command or query. A missing handler or ambiguous registration must produce an explicit configuration or dispatch failure rather than selecting an implementation arbitrarily. Exception types for these cases have not been defined yet.

## Queries

A query performs a read without changing business state. The flow preserves the endpoint's own contracts:

```text
Request → mapper → Query<T> → QueryHandler<T>
        → feature-specific handler → domain/ports
        → Mono<T> → map to Response → Mono<Response>
```

The endpoint does not turn a read into a command merely to reuse the write flow. Requests and responses remain specific to the operation, and mappers stay in the feature package.

## Organization example

```text
application/features/
└── openAccount/
    ├── OpenAccountEndpoint
    ├── OpenAccountRequest
    ├── OpenAccountResponse
    ├── OpenAccountCommand
    ├── OpenAccountHandler
    └── OpenAccountMapper
```

Names are illustrative. A read feature has its own `Query<T>` implementation instead of a command. A separate application result can be added when needed. Common abstractions belong in `shared` and are not duplicated in each feature.

## Reactive behavior with WebFlux

Command and query execution is reactive. Requests, responses, commands, and queries can be ordinary objects; reactive behavior is expressed by the pipeline and `Mono`/`Flux` publishers, not by wrapping every object field in a publisher.

- `Mono<Response>` represents zero or one response element, according to the operation's contract.
- `Flux<Response>` represents a sequence of elements, according to the endpoint's contract.
- `map` converts a value synchronously, such as a result into a response.
- `flatMap` chains an operation returning another publisher; `flatMapMany` can turn one result into a stream of multiple elements.

Current handler contracts offer only `Mono<T>`. `Flux<T>` is already used by `BaseRepository.findAll()`, but there is no handler contract for streaming queries yet. The discussion of `Flux<Response>` describes WebFlux capabilities, not an existing handler signature.

The endpoint returns the publisher to WebFlux, which manages subscription. It must not call `block()` or `subscribe()` to obtain or send the response.

The flow must not perform blocking I/O on reactive processing threads. Adapter choices and legacy libraries must preserve this condition; returning `Mono` alone does not make a blocking operation nonblocking.

References: [WebFlux](https://docs.spring.io/spring-framework/reference/web/webflux.html) and [Project Reactor](https://projectreactor.io/docs/core/release/reference/).

## Validation and failures

Request validation checks the input contract. Invariants, such as preventing an invalid aggregate operation, belong to the domain.

Handlers access integrations through ports rather than external implementations directly. Failures propagate through the reactive pipeline to HTTP boundary error handling. Status codes, error formats, and exception translation policy will be defined in a future review.

Shared already defines `RepositoryReadException` for technical read failures, `RepositoryWriteException` for writes or deletions, `CommandExecutionException` for command execution failures, and `QueryExecutionException` for query execution failures. Preserve the original cause when translating a failure. Port failures and domain exceptions can retain their original types through a handler.

A missing result is not a query or repository error: a query without a result completes empty. Do not convert absence into an exception using `switchIfEmpty(Mono.error(...))`. Each operation's empty HTTP response behavior will be defined later.

## Template for new documentation

Use the [feature template](templates/feature.md) to document an operation. Fill in only known decisions and keep open items explicit. The template does not replace business rule design or require every section to be implemented at once.
