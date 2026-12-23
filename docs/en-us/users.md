# Users module core

[Português (Brasil)](../users.md) | **English (US)**

## Responsibility

A user represents an identity for accessing SimuBank. It does not represent a banking customer: taxpayer IDs such as CPF, addresses, accounts, balances, and customer registration data belong to their respective business modules.

The core contains the `User` aggregate, the `Email` value object, the `UserStatus` and `UserOperation` enums, the validated `UserState` snapshot, domain exceptions, and the `UserRepository` port. Persistence now has a [PostgreSQL/R2DBC adapter with logging](users-persistence.md). The [HTTP features](users-features.md) implement lifecycle operations, email confirmation, and the deletion webhook. Credential creation and changes use the shared password hashing service; session authentication and route protection are described in the [authentication module](authentication.md).

## Organization

```text
apis/users/
├── pom.xml
└── src/
    ├── main/java/com/jvond/simubank/apis/users/domain/
    │   ├── aggregates/
    │   │   ├── User.java
    │   │   ├── UserStatus.java
    │   │   ├── UserOperation.java
    │   │   └── UserState.java
    │   ├── valueobjects/
    │   │   └── Email.java
    │   ├── ports/
    │   │   └── UserRepository.java
    │   └── exceptions/
    │       ├── InvalidUserDataException.java
    │       ├── InvalidUserStateException.java
    │       └── ImmediateUserDeletionException.java
    └── test/
```

`simubank-users` depends on `simubank-shared`. The application depends on `simubank-users`. The domain does not depend on Spring or R2DBC; the adapter and configuration use those dependencies. Reactive types belong in the port; the aggregate enforces its rules synchronously without I/O.

Module identification and events with Spring Modulith remain an architectural proposal. This core does not introduce integration with that library.

## User data

| Property | Type and meaning |
| --- | --- |
| `id` | Required, stable UUID supplied when registering the user. |
| `email` | Required, normalized value object. |
| `displayName` | Required display name containing 1 to 100 characters after trimming surrounding whitespace. |
| `status` | Current lifecycle state. |
| `createdAt` | Immutable creation timestamp. |
| `updatedAt` | Most recent change timestamp. |
| `deactivatedAt` | Most recent explicit deactivation; remains available after reactivation. |
| `deletionRequestedAt` | Deletion request timestamp while a schedule exists. |
| `deletionScheduledAt` | Timestamp from which deletion can be processed. |
| `version` | Optional persisted-state version carried by `UserState` for concurrency control. |

Optional timestamps are exposed as `Optional<Instant>`. States preceding a block or deletion schedule are retained internally to restore the user correctly. No public setters allow arbitrary status changes or earlier deletion.

## Email

`Email` trims surrounding whitespace and normalizes case using `Locale.ROOT`. Thus `USER@Example.com` and `user@example.com` represent the same application email identity. It does not remove dots or aliases such as `+tag`, since these rules depend on the provider.

Validation accepts conventional ASCII addresses with at least two domain labels, limits the address to 254 characters and its local part to 64, and rejects empty parts, whitespace, and invalid domain labels. This does not verify delivery or address ownership; international addresses and special formats are outside this stage.

The repository uses `Email` for lookups. Cross-user uniqueness is enforced by the use case and an atomic constraint in the persistence adapter; an isolated `existsByEmail` lookup does not eliminate race conditions.

## Status and behavior

| Status | Access | Core behavior |
| --- | --- | --- |
| `PENDING` | No | Initial state; allows activation, blocking, deactivation, email updates, or scheduling deletion. |
| `ACTIVE` | Yes | Allows email updates, blocking, deactivation, or scheduling deletion. |
| `BLOCKED` | No | Allows unblocking or scheduling deletion. Activation or deactivation cannot bypass the block. |
| `INACTIVE` | No | Allows explicit reactivation or scheduling deletion. |
| `DELETION_SCHEDULED` | No | Allows canceling deletion; prevents activation, email updates, blocking, and deactivation. |

`canAccess()` returns `true` only for `ACTIVE`. This is a domain decision, not an HTTP authentication or authorization implementation. The authentication HTTP boundary enforces this decision before allowing operations that require active access.

Operations and their allowed states are defined in the `UserOperation` enum. `requireStatus(UserOperation)` checks this policy without strings or state lists at call sites. See [Domain dependency boundaries](domain-boundaries.md) for core isolation tests.

`activate` allows `PENDING` or `INACTIVE` to become `ACTIVE`. The email verification feature checks ownership before calling this operation; no HTTP action bypasses confirmation.

`unblock` restores the state preceding the block. A user blocked while pending returns to `PENDING` without automatically gaining access.

`updateEmail` changes only the email in `PENDING` or `ACTIVE`. Invalid changes do not partially mutate the aggregate. Changing the canonical email sets the status to `PENDING` and requires fresh email confirmation.

## Deletion and deactivation

There is no immediate deletion operation on the aggregate.

`scheduleDeletion()` obtains the current time internally, immediately changes the status to `DELETION_SCHEDULED`, removes access, and sets `deletionScheduledAt` to **30 full days after the request**, using `Duration.ofDays(30)` and `Instant`. This means 720 hours, independent of daylight saving time.

`isDeletionDue()` obtains the current time internally and returns `true` only when the status is still `DELETION_SCHEDULED` and the scheduled timestamp has arrived. Even an instant before that boundary is not eligible.

A second schedule without cancellation is rejected. No parameter allows choosing or advancing the deletion date. `cancelDeletion` restores the exact preceding status, including a block, and clears scheduling timestamps. The HTTP flow requires confirmation by email code before the scheduled deadline. A new deletion request starts a new full 30-day delay.

`deactivate` stops access without removing identity or data. Deactivation and scheduling deletion are separate operations.

No public aggregate operation accepts `now`: `register(id, email, displayName)`, `updateEmail(email)`, `activate()`, `block()`, `unblock()`, `deactivate()`, `scheduleDeletion()`, `cancelDeletion()`, and `isDeletionDue()` obtain time internally when needed.

The default clock is `Clock.systemUTC()`. A package-private factory supports controlled clocks in boundary tests without exposing dates in public methods or waiting 90 real days. If the clock moves back before `updatedAt`, a change is rejected without partially mutating the aggregate.

### Inherited delete protection

Because `UserRepository` extends `BaseRepository<User, UUID>`, it overrides inherited `deleteById` with a default implementation returning `Mono.error(new ImmediateUserDeletionException())`, including calls through the base contract reference.

Future adapters must preserve this protection. A Java interface cannot technically prevent an adapter from overriding a default method; therefore, the contract prohibits using such an override to delete users, and every adapter implementation must be checked for compliance.

`deleteById` remains forbidden after 30 days. The dedicated `UserDeletionRepository` port and [deletion webhook](users-features.md) handle physical removal with atomic eligibility checks.

## UserRepository port

The repository extends the shared contract, retaining `save`, `findById`, `findAll`, and `existsById`, while blocking `deleteById`. It adds:

| Method | Return type | Semantics |
| --- | --- | --- |
| `findByEmail(Email)` | `Mono<User>` | Looks up the canonical email; completes empty when no user exists. |
| `existsByEmail(Email)` | `Mono<Boolean>` | Indicates whether the canonical email is in use. |
| `findPage(UserStatus, int, int)` | `Flux<User>` | Database pagination; optional status, zero-based page, size from 1 to 100. |
| `findByStatus(UserStatus)` | `Flux<User>` | Looks up users by status; can complete empty. |
| `findDueForDeletion(Instant)` | `Flux<User>` | Looks up only `DELETION_SCHEDULED` users whose scheduled timestamp is at or before the cutoff. Does not remove data. |

Missing results are not errors. Technical failures follow shared `RepositoryReadException` and `RepositoryWriteException` contracts. `ImmediateUserDeletionException` represents a domain rule violation, not a technical write failure.

`R2dbcUserAdapter` implements the port and preserves these semantics, delegating lookups to Spring Data R2DBC. A database constraint enforces email uniqueness. See [Persistence and logging](users-persistence.md) for mapping, transactions, and tests.

## Verification

From the root, run `.\mvnw.cmd clean verify` on Windows or `./mvnw clean verify` in other environments, using Java 21 with Docker running for PostgreSQL tests.

Tests cover the exact 30-day boundary, status-based access, state restoration when canceling deletion or unblocking, the inherited delete prohibition, email validation and normalization, and invalid changes rejected without partial mutation.

## Implemented features

See [User features and email verification](users-features.md) for routes, email confirmation, and physical deletion.

## User credentials

`User` includes an optional `PasswordHash` and `passwordUpdatedAt`. New HTTP registrations initialize the credential; restored legacy users may have neither value. `createPassword` and `changePassword` use `UserOperation` and the internal clock. Neither method accepts plaintext or changes lifecycle status. See [User passwords](users-passwords.md) for the complete contract.
