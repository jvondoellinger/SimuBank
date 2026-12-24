# User features and email verification

[Português (Brasil)](../users-features.md) | **English (US)**

## Organization

Each use case lives in `apis/users/.../application/features/<feature>/`, with its own endpoint, request/response, mapper, command or query, and handler. `UserCommandDispatcher` and `UserQueryDispatcher` route shared contracts to their registered handlers. Every handler returns `Mono<T>`; listing returns `Mono<Pagination<User>>`, which the mapper converts to an HTTP DTO.

The domain owns lifecycle and verification rules. Features consume ports; persistence, SendPulse SMTP, and code generation adapters implement those ports. `adapters.persistence.r2dbc` contains R2DBC details used by the adapters in `adapters.persistence`. R2DBC calls are reactive and do not use a persistence scheduler. SMTP uses Spring Mail on a dedicated bounded scheduler with configurable timeouts.

The [authentication module](authentication.md) protects routes through Spring Security. Users owns registration, verification and recovery, and checks ownership using the shared `CurrentActor` identity.

## Routes

| Method and route | Input | Result |
| --- | --- | --- |
| `POST /api/users/register` | `email`, `displayName`, `password` | `201`, public PENDING registration and verification request. |
| `POST /api/users` | `email`, `displayName`, `password` | `201`, administrative PENDING user creation and Location. |
| `GET /api/users/by-id?id=...` | UUID | `200` or `404`. |
| `GET /api/users/by-email?email=...` | Email | `200` or `404`. |
| `GET /api/users/email-availability?email=...` | Email | `200`, `available`. |
| `GET /api/users?status=PENDING&page=0&size=20` | Optional status; zero-based page, size from 1 to 100 | `200`, users and page information. |
| `PUT /api/users/email` | `userId`, `email` | `200` or `404`. Changing the email returns the user to `PENDING`. |
| `PUT /api/users/password` | `userId`, `currentPassword`, `newPassword` | `200`, user ID and password timestamp; requires current-password proof. |
| `POST /api/users/password-recovery` | `email` | `202`, requests a recovery code with a generic response. |
| `POST /api/users/password-recovery/confirm` | `email`, `code`, `newPassword` | `204`, resets password after code confirmation. |
| `POST /api/users/block` | `userId` in the JSON body | `200` or `404`. |
| `POST /api/users/unblock` | `userId` in the JSON body | `200` or `404`. |
| `POST /api/users/deactivate` | `userId` in the JSON body | `200` or `404`. |
| `POST /api/users/deletion` | `userId` in the JSON body | `202`, schedules deletion 30 days later. |
| `POST /api/users/deletion/cancellation` | Email | `202`, requests a cancellation code. |
| `POST /api/users/deletion/cancellation/confirm` | Email and code | `204`, cancels the current schedule and restores the previous status. |
| `POST /api/users/email-verifications` | `email` or `userId` in the JSON body | With `email`, returns an empty `202` and sends a code when eligible. With `userId`, returns `202` with `expiresAt` after delivery. |
| `POST /api/users/email-verifications/confirm` | `email` or `userId`, plus an eight-digit `code` | Activates the user. Returns `204` for `email` and `200` with the user for `userId`. |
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

## Password recovery

The recovery challenge, separate from registration confirmation, is described in [Passwords in user features](users-passwords.md#password-recovery). Shared per-account limits restrict recovery only. Cancellation of scheduled deletion will require an authenticated session when the authentication layer is integrated, without an email code.

## Physical deletion webhook

Upstash QStash triggers `POST /internal/users/deletions/process` every hour (CRON `0 * * * *`) with body `{"batchSize":500}`. Each user's deadline is 30 full days from their request. The schedule is external to the Java process and can wake the free Render Web Service. Temporary failures receive up to three retries, and later runs can recover pending deletions. The basic usage is 24 deliveries per day plus retries.

The endpoint receives the JWT signature in `Upstash-Signature` and verifies HMAC-SHA-256 (`HS256`), issuer `Upstash`, exact destination URL, expiration, initial validity time, and SHA-256 of the raw HTTP body before dispatching the command. Requests without a valid signature receive `401`. The configured URL is used for verification instead of trusting the request's host or proxy headers. The deadline is always checked in the database regardless of authentication or repeated deliveries.

### Job configuration

In the QStash dashboard, select a region and copy its current and next signing keys. Configure the backend:

| Variable | Purpose |
| --- | --- |
| `QSTASH_CURRENT_SIGNING_KEY` | Current key for JWT signature verification. |
| `QSTASH_NEXT_SIGNING_KEY` | Next key for rotation without a downtime window. |
| `QSTASH_DELETION_WEBHOOK_URL` | Exact public HTTPS URL, including `/internal/users/deletions/process`. |

Keep keys out of Git and logs, including local environments. If a key or URL is missing, the webhook rejects calls. After deploying the API, configure `QSTASH_TOKEN` and, where needed, `QSTASH_URL` with the official endpoint for the same region in the administrative environment, then run the provided script:

```powershell
.\scripts\configure-deletion-job.ps1
```

The script creates or updates schedule `simubank-user-deletion-hourly`, using `POST`, batch size 500, and a 120-second timeout to accommodate Render Free startup. Repeating it updates the schedule with the same ID. Check the URL, frequency, and deliveries in the dashboard. The endpoint accepts a signed empty body with default batch size 100, or `batchSize` from 1 to 500.

### Webhook signing key rotation

The current key signs messages. The application also accepts valid signatures made with the next key to prepare for rotation. Using **Roll keys** in the regional QStash dashboard promotes the next key to current and creates a new next key. Update both deployment environment variables to the active pair shown in the dashboard. If a key is compromised, rotate and update the variables promptly. Verification rejects expired, tampered, or out-of-pair signatures. The QStash IP list can provide additional protection when updated and when source IPs are verified correctly; the signature authenticates requests.

See [QStash signature verification](https://upstash.com/docs/qstash/howto/signature), [key rotation](https://upstash.com/docs/qstash/howto/roll-signing-keys), [schedule creation](https://upstash.com/docs/qstash/api-reference/schedules/create-a-schedule), and [IPv4 addresses](https://upstash.com/docs/api-reference/qstash/get-qstash-ipv4-addresses).

### Processing and consistency

The endpoint accepts neither deletion IDs nor cutoff dates. It selects only `DELETION_SCHEDULED` users whose 30-day deadline has elapsed according to server time. `UserDeletionRepository` is the dedicated port; `BaseRepository.deleteById` remains prohibited.

Deletion uses a conditional R2DBC command that rechecks UUID, version, status, and deadline in the database. Concurrent cancellation or changes cause a candidate to be skipped. Repeated or concurrent calls cannot remove the same user twice. The `user_email_verifications` foreign key uses `ON DELETE CASCADE` to remove the challenge too.

The response contains `scanned`, `deleted`, `skipped`, `failed`, and `batchLimitReached`. A full batch signals that further calls may be needed; remaining users stay eligible for later runs. Individual failures do not prevent other items and return `503` with counts; QStash can retry. Candidate selection failure also returns `503`.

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

Lifecycle POST and PUT operations receive the UUID `userId` in the JSON body. Deletion cancellation receives `email` when requested and `email` and `code` when confirmed. Mappers build commands exclusively from the validated request. Reads receive identifiers through the URL: `GET /api/users/by-id?id=<uuid>` and the verification link `/users/verify?id=<uuid>&code=<code>`. The HTML confirmation form posts `userId` and `code` in its body. Missing or malformed IDs return `400`.

## Cloud and authentication decisions

Email delivery uses SendPulse SMTP and email registration creates `PENDING`. The planned Firebase Authentication integration with Google will create users automatically as `ACTIVE` after identity validation. Local login and sessions are described in the [authentication module](authentication.md). See [Cloud providers and architecture](cloud-platform.md).
