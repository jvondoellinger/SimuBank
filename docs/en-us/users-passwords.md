# Passwords in user features

[Português (Brasil)](../users-passwords.md) | **English (US)**

## Registration

`POST /api/users` requires `email`, `displayName`, and `password`. The use case validates input and email uniqueness, invokes `shared.passwords.PasswordHasher`, initializes the aggregate's credential, and saves the user as `PENDING`.

The initial password policy requires 15 to 128 UTF-16 code units, nonblank input, valid Unicode, and permits spaces. It does not require uppercase letters, numbers, or special characters and neither normalizes nor trims input. The policy lives in `domain.policies.UserPasswordPolicy` and also applies when commands bypass HTTP. This stage does not screen against compromised-password databases.

`password` is input-only. Responses still use `UserDetails` and contain neither passwords nor hashes. Email confirmation remains responsible for changing `PENDING` to `ACTIVE`; password creation or changes do not activate users.

## Password changes

`PUT /api/users/password` accepts `userId`, `currentPassword`, and `newPassword`. Its endpoint, request, response, mapper, command, and handler live in the `changeuserpassword` slice, registered with `UserCommandDispatcher`.

The handler loads the user, checks status and credential presence, verifies the current password through the shared service, and hashes the new password. The new password must follow policy and differ from the current one. Saving uses the version read at the start; a concurrent update produces a conflict rather than replacing a more recent credential.

The `200` response contains only `userId` and `passwordUpdatedAt`, with `Cache-Control: no-store`.

| Condition | Response |
| --- | --- |
| Missing user | `404`, without a repository exception. |
| Incorrect current password | `403`, code `INVALID_CURRENT_PASSWORD`. |
| Invalid input, new password outside policy, or unchanged password | `400`. |
| `BLOCKED`, `INACTIVE`, `DELETION_SCHEDULED`, or missing credential | `409`. |
| Concurrent update with a stale version | `409`. |
| Technical hashing or persistence failure | `503`, without secret data. |

Changes are allowed only in `PENDING` and `ACTIVE` and preserve status. The email route `PUT /api/users/email` accepts `userId` and email; it does not modify credentials.

Session authentication remains a future stage. Normal password changes require the current password, and recovery uses a separate email challenge. Password-bearing routes must use HTTPS in production.

## Password recovery

Like registration and password changes, recovery uses `PasswordHasher`, with Argon2id, a random salt per hash, and a secret pepper applied through HMAC-SHA-256 prehashing. The new password follows the same policy, stays out of logs and responses, and replaces the credential only after valid confirmation.

| Route | JSON body | Outcome |
| --- | --- | --- |
| `POST /api/users/password-recovery` | `email` | `202` with no body, including missing, ineligible, or rate-limited accounts. |
| `POST /api/users/password-recovery/confirm` | `email`, `code`, `newPassword` | `204` after resetting the password. |

Only `ACTIVE` users with confirmed email are eligible. The request sends an eight-digit code valid for 15 minutes. The recovery code has a separate digest from the activation code, bound to the user's UUID and email. The challenge also stores the account version; a change to the email, password, or status invalidates the previous code.

### Recovery limits

- Up to three requests and five incorrect codes per account in a one-hour window starting with the first request.
- At least one minute between code deliveries. Reissuing a code during the same window replaces it while retaining previous failed attempts.
- When the limit is reached, recovery is temporarily unavailable. A new request after the window resets the counters. Account status and the existing password remain valid for normal access.
- An incorrect code or a code tied to outdated state returns `400 INVALID_CODE`, an expired code returns `410 EXPIRED`, a consumed code returns `410 ALREADY_USED` if its binding is still valid, and excessive attempts return `429 TOO_MANY_ATTEMPTS`.

The request endpoint returns the same HTTP response for existing and nonexistent accounts. IP-based rate limiting and session authentication belong to the authentication layer. Recovery preserves account status. Confirmation consumes the challenge and resets the password in one transaction, serializing concurrent operations per user. After success, an email notifies the user that the credential changed. If notification delivery fails, the reset password remains valid. Session invalidation will be implemented with authentication.

The PostgreSQL table `simubank.user_password_recoveries` persists the digest, timestamps, account version, and counters. All instances using the same PostgreSQL database and `USERS_VERIFICATION_SECRET` share those limits. The application stores no plaintext code. Delivery uses the `UserEmailSender` port and shared `EmailSender`.

## Aggregate and domain

`PasswordHash` is an opaque value object limited to 512 printable ASCII characters, with a redacted `toString()`. The domain receives only this encoded object; the aggregate does not store plaintext passwords.

`User.createPassword(PasswordHash)` initializes the credential and rejects replacing an existing one. `User.changePassword(PasswordHash)` requires an existing credential; current-password verification occurs in the use case before this operation. `User.recoverPassword(PasswordHash)` sets a new credential after challenge verification for an `ACTIVE` user. All three operations use `UserOperation` and the internal clock, without a `now` parameter.

`passwordUpdatedAt` records credential initialization or replacement and also updates `updatedAt`. `UserState` carries the hash and timestamp for persistence/restoration, requiring both to be absent or both present, with a timestamp inside the user's history. The `PasswordHash` string representation hides its value.

## Persistence and migration

PostgreSQL baseline `V1__create_users_and_email_verifications.sql` creates `password_hash` (`VARCHAR(512)`) and `password_updated_at` (`TIMESTAMP(6) WITH TIME ZONE`) in the `simubank` schema. The R2DBC mapper preserves the value and normalizes timestamp precision. The adapter delegates writes to Spring Data R2DBC with optimistic locking. The MySQL V3 migration remains historical only.

Migration leaves both fields null for existing records, without generating default passwords or invented hashes. New HTTP registrations always initialize a credential before saving. Existing users without credentials cannot use the change route. If `ACTIVE`, email recovery can establish a credential after proof of email possession.

The hash belongs to the user's row and is removed with it by the due-deletion webhook. Profile updates, email confirmation, blocking, deletion cancellation, and other operations preserve the credential.

## Protection and verification

The [shared service](password-hashing.md) uses Argon2id, random salt, and a required environment-only pepper. Defaults remain 19 MiB, two iterations, parallelism one, and one configurable worker.

Requests and commands hide their contents in `toString()`; password fields have input-only serialization. Temporary handler `char[]` buffers are cleared on termination. Immutable request Strings depend on garbage collection. Passwords, hashes, and pepper are excluded from application responses, error messages, and logs.

Run `.\mvnw.cmd clean verify` with Java 21 and Docker. Tests verify aggregate invariants, policy, redaction, verification/hash/save ordering, failures without persistence, migration/schema, real persistence, concurrency, and HTTP routes with real Argon2id.
