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

Session authentication remains outside this stage, as previously scoped. Changes require the current password; there is no public reset without this proof. Password-bearing routes must be published over HTTPS in production.

## Aggregate and domain

`PasswordHash` is an opaque value object limited to 512 printable ASCII characters, with a redacted `toString()`. The domain receives only this encoded object; the aggregate does not store plaintext passwords.

`User.createPassword(PasswordHash)` initializes the credential and rejects replacing an existing one. `User.changePassword(PasswordHash)` requires an existing credential; current-password verification occurs in the use case before this operation. Both use `UserOperation` and the internal clock, without a `now` parameter.

`passwordUpdatedAt` records credential initialization or replacement and also updates `updatedAt`. `UserState` carries the hash and timestamp for persistence/restoration, requiring both to be absent or both present, with a timestamp inside the user's history. The `PasswordHash` string representation hides its value.

## Persistence and migration

PostgreSQL baseline `V1__create_users_and_email_verifications.sql` creates `password_hash` (`VARCHAR(512)`) and `password_updated_at` (`TIMESTAMP(6) WITH TIME ZONE`) in the `simubank` schema. The R2DBC mapper preserves the value and normalizes timestamp precision. The adapter delegates writes to Spring Data R2DBC with optimistic locking. The MySQL V3 migration remains historical only.

Migration leaves both fields null for existing records, without generating default passwords or invented hashes. New HTTP registrations always initialize a credential before saving. Existing users without credentials cannot use the change route: they require a trustworthy recovery flow to be defined later. The initial-credential domain operation is available for that future use case.

The hash belongs to the user's row and is removed with it by the due-deletion webhook. Profile updates, email confirmation, blocking, deletion cancellation, and other operations preserve the credential.

## Protection and verification

The [shared service](password-hashing.md) uses Argon2id, random salt, and a required environment-only pepper. Defaults remain 19 MiB, two iterations, parallelism one, and one configurable worker.

Requests and commands hide their contents in `toString()`; password fields have input-only serialization. Temporary handler `char[]` buffers are cleared on termination. Immutable request Strings depend on garbage collection. Passwords, hashes, and pepper are excluded from application responses, error messages, and logs.

Run `.\mvnw.cmd clean verify` with Java 21 and Docker. Tests verify aggregate invariants, policy, redaction, verification/hash/save ordering, failures without persistence, migration/schema, real persistence, concurrency, and HTTP routes with real Argon2id.
