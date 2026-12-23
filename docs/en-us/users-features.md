# User features and email verification

[Português (Brasil)](../users-features.md) | **English (US)**

## Organization

Each use case lives in `apis/users/.../application/features/<feature>/`, with its own endpoint, request/response, mapper, command or query, and handler. `UserCommandDispatcher` and `UserQueryDispatcher` route shared contracts to their registered handlers. Every handler returns `Mono<T>`; listing returns `Mono<Pagination<User>>`, which the mapper converts to an HTTP DTO.

The domain owns lifecycle and verification rules. Features consume ports; persistence, SendPulse SMTP, and code generation adapters implement those ports. `adapters.persistence.r2dbc` contains R2DBC details used by the adapters in `adapters.persistence`. R2DBC calls are reactive and do not use a persistence scheduler. SMTP uses Spring Mail on a dedicated bounded scheduler with configurable timeouts.

This stage does not implement authentication, as agreed in the scope.

## Routes

| Method and route | Input | Result |
| --- | --- | --- |
| `POST /api/users` | `email`, `displayName`, `password` | `201`, `PENDING` user and `Location`. |
| `GET /api/users/by-id?id=...` | UUID | `200` or `404`. |
| `GET /api/users/by-email?email=...` | Email | `200` or `404`. |
| `GET /api/users/email-availability?email=...` | Email | `200`, `available`. |
| `GET /api/users?status=PENDING&page=0&size=20` | Optional status; zero-based page, size from 1 to 100 | `200`, users and page information. |
| `PUT /api/users/email` | `userId`, `email` | `200` or `404`. Changing the email returns the user to `PENDING`. |
| `PUT /api/users/password` | `userId`, `currentPassword`, `newPassword` | `200`, user ID and password timestamp; requires current-password proof. |
| `POST /api/users/block` | `userId` in the JSON body | `200` or `404`. |
| `POST /api/users/unblock` | `userId` in the JSON body | `200` or `404`. |
| `POST /api/users/deactivate` | `userId` in the JSON body | `200` or `404`. |
| `POST /api/users/deletion` | `userId` in the JSON body | `202`, schedules deletion 90 days later. |
| `DELETE /api/users/deletion?id=...` | UUID in the URL | `200`, cancels the schedule and restores the previous status. |
| `POST /api/users/email-verifications` | `userId` in the JSON body | `202`, sends email and returns only `expiresAt`. |
| `POST /api/users/email-verifications/confirm` | `userId`, `code`, an eight-digit string | `200`, `ACTIVE` user. |
| `GET /users/verify?id=...&code=...` | Link received by email | HTML confirmation form. Does not activate the user. |
| `POST /users/verify` | Form with `userId` and `code` | Confirms the code and displays activation. |
| `POST /internal/users/deletions/process` | Optional body with `batchSize`, default 100, from 1 to 500 | Processing counts. |

User responses contain identity, email, display name, status, timestamps, and version. They do not expose internal status history, verification codes, or digests. Listing is paginated in the database and does not include a total count.

There is no immediate deletion route or HTTP `ACTIVATE` action. Missing queries complete normally at the repository; individual endpoints return `404`. Duplicate emails and state/version conflicts return `409`; invalid inputs return `400`; database or email provider failures return `503`. Errors use `ProblemDetail` without raw dependency messages.

## Email confirmation

1. Create the user. It starts as `PENDING`, without access.
2. Request verification through its route. SendPulse receives the code and a URL containing the user UUID and code.
3. Submit the code to the confirmation route or open the URL and confirm the form. Only valid confirmation changes the user to `ACTIVE`.

The code is an **eight-digit string**, preserving leading zeros, generated with `SecureRandom`. It expires after 15 minutes, permits at most five incorrect attempts, and requires at least one minute between sends. Once attempts are exhausted, a new send is allowed only after the challenge expires. Expired or consumed codes return `410`; attempt or resend limits return `429`. A new send replaces the previous challenge.

The database stores only HMAC-SHA-256 bound to the UUID, canonical email, and code, using a configurable secret; it does not store the plaintext code. Comparison uses `MessageDigest.isEqual`. Time is obtained internally without a client-provided timestamp.

Only `PENDING` or `INACTIVE` users may request and confirm verification. Blocking and scheduled deletion prevent activation. Changing an active user's email requires fresh verification and invalidates the challenge bound to the previous address. Unblocking restores the previous status without implicit activation.

Incorrect attempts are committed before the HTTP error. Activating the user and consuming the challenge happen in the same transaction, with version control preventing replay and lost concurrent updates. The HTTP request occurs after challenge persistence; provider rejection or communication failure returns `503`, and a new request observes the resend delay. This stage has no email queue or outbox.

Opening the link with `GET` does not mutate state: automated email readers do not consume the code. The page and confirmation response use `Cache-Control: no-store` and `Referrer-Policy: no-referrer`.

## Physical deletion webhook

A cron job, messaging consumer, or other process may call:

```sh
curl -X POST http://localhost:8080/internal/users/deletions/process \
  -H 'Content-Type: application/json' -d '{"batchSize":100}'
```

The endpoint accepts neither deletion IDs nor cutoff dates. It selects only `DELETION_SCHEDULED` users whose 90-day deadline has elapsed according to server time. `UserDeletionRepository` is the dedicated port; `BaseRepository.deleteById` remains prohibited.

Deletion uses a conditional R2DBC command that rechecks UUID, version, status, and deadline in the database. Concurrent cancellation or changes cause a candidate to be skipped. Repeated or concurrent calls cannot remove the same user twice. The `user_email_verifications` foreign key uses `ON DELETE CASCADE` to remove the challenge too.

The response contains `scanned`, `deleted`, `skipped`, `failed`, and `batchLimitReached`. A full batch means another call may be needed; it does not guarantee more items exist. Individual failures do not prevent processing other items and produce `503` with counts; callers may retry. Candidate selection failure also produces `503`. This stage starts no scheduler or message broker inside the application.

## SendPulse SMTP and environment variables

`VerificationUserEmailSender` composes an `EmailMessage` and delegates to the shared `EmailSender`. `SendPulseEmailSender` sends authenticated UTF-8 MIME email through SendPulse SMTP. See [SendPulse SMTP](sendpulse.md) for required credentials, TLS, timeouts, bounded workers, and local SMTP tests. `USERS_VERIFICATION_SECRET` and `USERS_PUBLIC_BASE_URL` remain required for code digests and confirmation URLs.

For local execution, start PostgreSQL with `docker compose --env-file .env up -d postgres`, configure the required database, SMTP, verification, and pepper variables in the Java process environment, and run:

```powershell
.\mvnw.cmd -pl application -am package -DskipTests
java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar
```

## Verification

Run `.\mvnw.cmd clean verify` with Java 21 and Docker. Tests use isolated PostgreSQL through Testcontainers and authenticated local SMTP through GreenMail; they send no real email and use no real credentials. They cover HTTP routes, SMTP sending, initially pending users, confirmation and replay, attempts and expiration, email changes, queries, conflicts, scheduling, concurrent cancellation, physical deletion and cascading, activation rollback with a stale version, domain isolation, MIME content and authentication, and absence of sensitive values in email errors and logs. Actual delivery through a configured SendPulse account must be validated separately.

See [User passwords](users-passwords.md) for policy, aggregate operations, current-password verification, and legacy-record migration.

## Lifecycle operations

Each operation owns its request, response, command, mapper, endpoint, and handler in `application/features/blockuser`, `unblockuser`, or `deactivateuser`. The sibling `application/models` package contains the shared `UserDetails` response projection. There is no generic status command or `action` body: handlers call `block()`, `unblock()`, or `deactivate()` directly on the aggregate. Blocking removes access; unblocking restores the preceding state (a pending user stays pending); deactivation records its timestamp and removes access. Invalid transitions return `409`. The former `PATCH /api/users/status` route was removed and returns `404`.

## Explicit application contracts

`updateuseremail` owns `UpdateUserEmailHandler` and changes only the email via `User.updateEmail`. Requests contain only `email`; display name and credentials remain unchanged. A changed canonical email returns the user to `PENDING` for verification. The former profile update route is removed.

`getuserspage` owns `GetUsersPageHandler`, whose query and handler return `Mono<Pagination<User>>`. HTTP responses contain `pagination: { items, page, size }`, with `UserDetails` items, a zero-based page index, and the requested size (1–100, default 20). Empty pages retain these metadata fields. No total count or last-page flag is inferred from a partial result.

Dispatchers live in `application.dispatch`. The controller advice is `application.exceptionhandlers.UserApiExceptionHandler`. Neither package represents a feature.

## User ID transport

POST and PUT operations receive a required UUID `userId` in the JSON body. Deletion cancellation uses `DELETE /api/users/deletion?id=<uuid>`, without a body. Mappers build commands exclusively from the validated request. Reads receive identifiers through the URL: `GET /api/users/by-id?id=<uuid>` and the verification link `/users/verify?id=<uuid>&code=<code>`. The HTML confirmation form posts `userId` and `code` in its body. Missing or malformed IDs return `400`.

## Cloud and authentication decisions

Email delivery uses SendPulse SMTP and email registration creates `PENDING`. The planned Firebase Authentication integration with Google will create users automatically as `ACTIVE` after identity validation. That authentication integration remains pending. See [Cloud providers and architecture](cloud-platform.md).
