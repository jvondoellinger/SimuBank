# [Feature name]

[Português (Brasil)](../../templates/feature.md) | **English (US)**

> Initial template for gradual completion. Remove instructions when documenting a real feature. Mark decisions not yet made as “To be defined.”

## Goal

[What business need does this feature address?]

## Module and aggregate

- Owning module: [name].
- Aggregate root: [name].
- Feature package: `apis/[apiExample]/application/features/[featureExample]`.

## HTTP input

- Method and route: [to be defined].
- Dedicated request: [name and fields].
- Input validation: [format, required values, and limits].

## Command or query and dispatch

- Operation type: [command for a change or query for a read].
- Contract: [implementation of `Command<T>` or `Query<T>`].
- Logical result `T`: [type].
- Handler return type: `Mono<T>`; direct `Flux<T>` support remains to be defined.
- Specific handler: [class inside the feature].
- Handler contract: [`CommandHandler<T>` or `QueryHandler<T>`].
- Registration and dispatch: [how to locate the specific handler; implementation remains to be defined].

## Use case flow

1. Receive and validate the request.
2. Map the request to a command or query.
3. Invoke `CommandHandler<T>` or `QueryHandler<T>`, depending on the operation.
4. Execute the specific handler, enforcing domain rules and using ports.
5. Map the result to the response inside the reactive pipeline.
6. Return the publisher to WebFlux.

[Describe the operation-specific steps.]

## Domain rules

[Describe invariants, preconditions, state changes, and business exceptions. Identify the responsible aggregate.]

## Ports and adapters

| Need | Domain port | Responsible adapter |
| --- | --- | --- |
| [need] | [contract] | [implementation or to be defined] |

## HTTP output

- Dedicated response: [name and fields].
- Success status: [to be defined].
- Missing-result behavior: [to be defined].
- Errors and HTTP translation: [to be defined].
- Mappers: [request → command/query; result → response].

## Events and background processing

[When applicable, record published or consumed events, cross-module contracts, and background entry points. State when this does not apply.]

## Configuration

[Feature-specific configuration and module configuration in `configs/`, if any.]

## Acceptance criteria

- [Observable outcome of the success scenario].
- [Behavior when a business rule is violated].
- [Relevant behavior when an integration fails].

## Open review items

[Record open decisions, including transactions, idempotency, and event delivery when applicable.]
