# User features and email verification

[Português (Brasil)](../users-features.md) | **English (US)**

## Organization

Each use case lives in `apis/users/.../features/<feature>/`, with its own endpoint, request/response, mapper, command or query, and handler. `UserCommandDispatcher` and `UserQueryDispatcher` route shared contracts to their registered handlers. Every handler returns `Mono<T>`; listing returns `Mono<List<User>>`, which the mapper converts to an HTTP DTO.

The domain owns lifecycle and verification rules. Features consume ports; persistence, SMTP, and code generation adapters implement those ports. `adapters.persistence.jpa` contains JPA details used by the adapters in `adapters.persistence`. Blocking JPA and SMTP calls run on dedicated bounded schedulers outside WebFlux threads.

This stage does not implement authentication, as agreed in the scope.

## Routes

| Method and route | Input | Result |
| --- | --- | --- |
| `POST /api/users` | `email`, `displayName` | `201`, `PENDING` user and `Location`. |
| `GET /api/users/{userId}` | UUID | `200` or `404`. |
| `GET /api/users/by-email?email=...` | Email | `200` or `404`. |
| `GET /api/users/email-availability?email=...` | Email | `200`, `available`. |
| `GET /api/users?status=PENDING&page=0&size=20` | Optional status; zero-based page, size from 1 to 100 | `200`, users and page information. |
| `PUT /api/users/{userId}` | `email`, `displayName` | `200` or `404`. Changing the email returns the user to `PENDING`. |
| `PATCH /api/users/{userId}/status` | `action`: `BLOCK`, `UNBLOCK`, or `DEACTIVATE` | `200` or `404`. |
| `POST /api/users/{userId}/deletion` | No body | `202`, schedules deletion 90 days later. |
| `DELETE /api/users/{userId}/deletion` | No body | `200`, cancels the schedule and restores the previous status. |
| `POST /api/users/{userId}/email-verifications` | No body | `202`, sends email and returns only `expiresAt`. |
| `POST /api/users/{userId}/email-verifications/confirm` | `code`, an eight-digit string | `200`, `ACTIVE` user. |
| `GET /users/verify?userId=...&code=...` | Link received by email | HTML confirmation form. Does not activate the user. |
| `POST /users/verify` | Form with `userId` and `code` | Confirms the code and displays activation. |
| `POST /internal/users/deletions/process` | Optional body with `batchSize`, default 100, from 1 to 500 | Processing counts. |

User responses contain identity, email, display name, status, timestamps, and version. They do not expose internal status history, verification codes, or digests. Listing is paginated in the database and does not include a total count.

There is no immediate deletion route or HTTP `ACTIVATE` action. Missing queries complete normally at the repository; individual endpoints return `404`. Duplicate emails and state/version conflicts return `409`; invalid inputs return `400`; database or SMTP failures return `503`. Errors use `ProblemDetail` without raw dependency messages.

## Email confirmation

1. Create the user. It starts as `PENDING`, without access.
2. Request verification through its route. SMTP delivers the code and a URL containing the user UUID and code.
3. Submit the code to the confirmation route or open the URL and confirm the form. Only valid confirmation changes the user to `ACTIVE`.

The code is an **eight-digit string**, preserving leading zeros, generated with `SecureRandom`. It expires after 15 minutes, permits at most five incorrect attempts, and requires at least one minute between sends. Once attempts are exhausted, a new send is allowed only after the challenge expires. Expired or consumed codes return `410`; attempt or resend limits return `429`. A new send replaces the previous challenge.

The database stores only HMAC-SHA-256 bound to the UUID, canonical email, and code, using a configurable secret; it does not store the plaintext code. Comparison uses `MessageDigest.isEqual`. Time is obtained internally without a client-provided timestamp.

Only `PENDING` or `INACTIVE` users may request and confirm verification. Blocking and scheduled deletion prevent activation. Changing an active user's email requires fresh verification and invalidates the challenge bound to the previous address. Unblocking restores the previous status without implicit activation.

Incorrect attempts are committed before the HTTP error. Activating the user and consuming the challenge happen in the same transaction, with version control preventing replay and lost concurrent updates. SMTP delivery occurs after challenge persistence; delivery failure returns `503`, and a new request observes the resend delay. This stage has no email queue or outbox.

Opening the link with `GET` does not mutate state: automated email readers do not consume the code. The page and confirmation response use `Cache-Control: no-store` and `Referrer-Policy: no-referrer`.

## Physical deletion webhook

A cron job, messaging consumer, or other process may call:

```sh
curl -X POST http://localhost:8080/internal/users/deletions/process \
  -H 'Content-Type: application/json' -d '{"batchSize":100}'
```

The endpoint accepts neither deletion IDs nor cutoff dates. It selects only `DELETION_SCHEDULED` users whose 90-day deadline has elapsed according to server time. `UserDeletionRepository` is the dedicated port; `BaseRepository.deleteById` remains prohibited.

Deletion uses a conditional JPA command that rechecks UUID, version, status, and deadline in the database. Concurrent cancellation or changes cause a candidate to be skipped. Repeated or concurrent calls cannot remove the same user twice. The `user_email_verifications` foreign key uses `ON DELETE CASCADE` to remove the challenge too.

The response contains `scanned`, `deleted`, `skipped`, `failed`, and `batchLimitReached`. A full batch means another call may be needed; it does not guarantee more items exist. Individual failures do not prevent processing other items and produce `503` with counts; callers may retry. Candidate selection failure also produces `503`. This stage starts no scheduler or message broker inside the application.

## SMTP and local execution

With Docker and `.env` prepared according to [Persistence](users-persistence.md):

```powershell
docker compose --env-file .env up -d mysql mailpit
$env:MYSQL_PASSWORD = 'your-local-password'
$env:USERS_VERIFICATION_SECRET = 'replace-with-a-random-secret-of-at-least-32-characters'
.\mvnw.cmd package '-DskipTests' '-DskipITs'
java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar
```

Compose does not export `.env` to the Java process: also set changed variables in the application environment. Mailpit receives SMTP at `localhost:1025` and displays messages at `http://localhost:8025`. Its ports bind only to `127.0.0.1`.

| Variable | Usage |
| --- | --- |
| `USERS_VERIFICATION_SECRET` | Required, at least 32 characters. Changing it invalidates codes issued with the previous secret. |
| `USERS_EMAIL_FROM` | Sender; default `no-reply@simubank.local`. |
| `USERS_PUBLIC_BASE_URL` | Public URL used in links; default `http://localhost:8080`. |
| `SMTP_HOST`, `SMTP_PORT` | Defaults `localhost`, `1025`. |
| `SMTP_USERNAME`, `SMTP_PASSWORD` | Credentials for the configured server; empty by default. |
| `SMTP_AUTH`, `SMTP_STARTTLS` | Default `false` for Mailpit; configure according to your provider. |

SMTP connection, read, and write timeouts are five seconds. Configure a real SMTP server for external delivery. SLF4J/Log4j2 logs record start, completion, absence, cancellation, and failure as applicable, without emails, codes, confirmation URLs, or raw dependency messages.

## Verification

Run `.\mvnw.cmd clean verify` with Java 21 and Docker. Tests use isolated MySQL and Mailpit containers through Testcontainers. They cover HTTP routes, SMTP delivery, initially pending users, confirmation and replay, attempts and expiration, email changes, queries, conflicts, scheduling, concurrent cancellation, physical deletion and cascading, activation rollback with a stale version, and domain isolation.
