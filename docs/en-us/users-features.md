# User features and email verification

[Português (Brasil)](../users-features.md) | **English (US)**

## Organization

Each use case lives in `apis/users/.../application/features/<feature>/`, with its own endpoint, request/response, mapper, command or query, and handler. `UserCommandDispatcher` and `UserQueryDispatcher` route shared contracts to their registered handlers. Every handler returns `Mono<T>`; listing returns `Mono<Pagination<User>>`, which the mapper converts to an HTTP DTO.

The domain owns lifecycle and verification rules. Features consume ports; persistence, SimpleMail HTTP API, and code generation adapters implement those ports. `adapters.persistence.r2dbc` contains R2DBC details used by the adapters in `adapters.persistence`. R2DBC calls are reactive and do not use a persistence scheduler. SimpleMail calls use reactive `WebClient`, with a configurable timeout and no blocking mail scheduler.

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
2. Request verification through its route. SimpleMail receives the code and a URL containing the user UUID and code.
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

## SimpleMail and environment variables

`VerificationUserEmailSender` implements `UserEmailSender` and composes an `EmailMessage` for the [shared `EmailSender` port](shared.md#shared-email-delivery). The implementation `shared.adapters.email.simplemail.SimpleMailEmailSender` handles the [SimpleMail HTTP API](https://www.simplemail.dev/). The public examples document JSON `POST` requests authenticated with the `token` header. The adapter supplies `recipient`, `sender`, `subject`, `dev_mode`, and template `variables`, including the code in `body_text` and confirmation link in `cta_url`. No Java SDK is assumed: the integration uses Spring WebClient.

Configure the exact endpoint supplied by your SimpleMail account in `SIMPLEMAIL_API_URL`; the public example uses an endpoint placeholder. No guessed endpoint or real account data is embedded in source code. Provider `2xx` means the request was accepted, not confirmed inbox delivery. Non-`2xx`, timeout, and connection failures produce a sanitized `503`. Provider response bodies and exception messages are discarded; no automatic retry is used, avoiding duplicate sends.

| Variable | Usage |
| --- | --- |
| `SIMPLEMAIL_API_URL` | Required, exact API endpoint from your account. |
| `SIMPLEMAIL_API_KEY` | Required, private API key sent only through the `token` header. |
| `SIMPLEMAIL_SENDER_EMAIL` | Required, sender configured with the provider. |
| `USERS_PUBLIC_BASE_URL` | Required, public application URL used in confirmation links. |
| `USERS_VERIFICATION_SECRET` | Required, at least 32 characters. Changing it invalidates existing verification digests. |
| `SIMPLEMAIL_DEV_MODE` | Default `false`. Set explicitly when using the provider's development mode. |
| `SIMPLEMAIL_TIMEOUT` | Positive duration; default `5s`. |

Endpoint, key, sender, public URL, and verification secret have no application defaults. Blank or missing values prevent startup. Remote URLs require HTTPS and reject embedded credentials, query parameters, and fragments. HTTP is allowed only for loopback development/test servers.

Provide these values in the application's environment, preferably through the deployment platform's secret manager. `.env.example` lists configuration names with sensitive fields empty; `.env` and `.env.*` remain ignored by Git. Compose does not export `.env` into the Java process. Database username and passwords must also be supplied through environment variables, with no credential defaults.

For local execution, start PostgreSQL with `docker compose --env-file .env up -d postgres`, configure the required variables in the Java process environment, then run:

```powershell
.\mvnw.cmd package '-DskipTests' '-DskipITs'
java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar
```

SMTP and Mailpit are no longer part of the application. Email adapter logs contain only provider name, operation ID, outcome (`started`, `accepted`, `failed`, `cancelled`), and error class. They do not contain keys, addresses, codes, confirmation links, payloads, or provider response bodies. HTTP client and codec logging is disabled in the supplied Log4j2 configuration. Cancellation cannot revoke a request already accepted by the provider.

## Verification

Run `.\mvnw.cmd clean verify` with Java 21 and Docker. Tests use isolated PostgreSQL through Testcontainers and an in-process HTTP server simulating the documented SimpleMail contract; they send no real email and use no real credentials. They cover HTTP routes, HTTP provider requests, initially pending users, confirmation and replay, attempts and expiration, email changes, queries, conflicts, scheduling, concurrent cancellation, physical deletion and cascading, activation rollback with a stale version, domain isolation, token header/payload mapping, and absence of sensitive values in email errors and logs. Actual delivery through a configured SimpleMail account must be validated separately.

See [User passwords](users-passwords.md) for policy, aggregate operations, current-password verification, and legacy-record migration.

## Lifecycle operations

Each operation owns its request, response, command, mapper, endpoint, and handler in `application/features/blockuser`, `unblockuser`, or `deactivateuser`. The sibling `application/models` package contains the shared `UserDetails` response projection. There is no generic status command or `action` body: handlers call `block()`, `unblock()`, or `deactivate()` directly on the aggregate. Blocking removes access; unblocking restores the preceding state (a pending user stays pending); deactivation records its timestamp and removes access. Invalid transitions return `409`. The former `PATCH /api/users/status` route was removed and returns `404`.

## Explicit application contracts

`updateuseremail` owns `UpdateUserEmailHandler` and changes only the email via `User.updateEmail`. Requests contain only `email`; display name and credentials remain unchanged. A changed canonical email returns the user to `PENDING` for verification. The former profile update route is removed.

`getuserspage` owns `GetUsersPageHandler`, whose query and handler return `Mono<Pagination<User>>`. HTTP responses contain `pagination: { items, page, size }`, with `UserDetails` items, a zero-based page index, and the requested size (1–100, default 20). Empty pages retain these metadata fields. No total count or last-page flag is inferred from a partial result.

Dispatchers live in `application.dispatch`. The controller advice is `application.exceptionhandlers.UserApiExceptionHandler`. Neither package represents a feature.

## User ID transport

POST and PUT operations receive a required UUID `userId` in the JSON body. Deletion cancellation uses `DELETE /api/users/deletion?id=<uuid>`, without a body. Mappers build commands exclusively from the validated request. Reads receive identifiers through the URL: `GET /api/users/by-id?id=<uuid>` and the verification link `/users/verify?id=<uuid>&code=<code>`. The HTML confirmation form posts `userId` and `code` in its body. Missing or malformed IDs return `400`.
