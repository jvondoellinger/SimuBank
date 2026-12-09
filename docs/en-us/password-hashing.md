# Password hashing with Argon2id

[Português (Brasil)](../password-hashing.md) | **English (US)**

## Contract and implementation

`shared.passwords.PasswordHasher` provides `Mono<String> hash(char[] password)` and `Mono<Boolean> matches(char[] password, String encodedHash)`. The adapter is `shared.adapters.passwords.argon2.Argon2idPasswordHasher`. It does not modify the caller's array: retain it unchanged until completion, then clear it. Compose the `Mono` in WebFlux features rather than calling `block()`.

The module supplies reusable infrastructure. Registration, credential persistence, and current-password changes are described in [User passwords](users-passwords.md). Session authentication and password recovery remain future work. There is no decryption operation.

## Salt and pepper

Spring Security Crypto generates a fresh random salt for every hash. First the service computes `Base64(HMAC-SHA-256(pepper, UTF-8(password)))`; Argon2id then processes that result using Bouncy Castle. Input is neither normalized nor trimmed. Invalid UTF-16 is rejected. Controlled temporary character, UTF-8 byte, and digest buffers are cleared; internal library Strings depend on garbage collection.

The storable result starts with `{argon2id-hmac-sha256-v1}` and includes the Argon2id PHC format: algorithm, version, memory, iterations, parallelism, salt, and hash. The identifier versions the HMAC composition. Store the complete result; it contains neither pepper nor password. Salt is public and included in the result.

`PASSWORD_PEPPER` is required and must contain Base64 encoding 32 to 64 random bytes, supplied through the environment and kept outside the database and source code. `.env.example` leaves it blank. Generate it once, store it in a secret manager, and reuse the same value across restarts and instances. Changing or losing it prevents verification of existing hashes; this stage has no old-pepper keyring or automatic migration.

PowerShell example generating the environment value **without printing it**; store it securely before closing the session:

```powershell
$passwordPepperBytes = [byte[]]::new(32)
[System.Security.Cryptography.RandomNumberGenerator]::Fill($passwordPepperBytes)
$env:PASSWORD_PEPPER = [Convert]::ToBase64String($passwordPepperBytes)
[Array]::Clear($passwordPepperBytes, 0, $passwordPepperBytes.Length)
```

## Resource configuration

`shared.configs.PasswordHashingProperties` is an immutable validated object bound through `@ConfigurationProperties("shared.password-hashing")`. `PasswordHashingConfiguration` registers it and the scheduler; both are injected into the adapter constructor. The configuration's `toString()` hides its values.

| Variable | Default | Effect |
| --- | --- | --- |
| `PASSWORD_PEPPER` | None | Secret Base64 pepper. |
| `PASSWORD_HASH_MEMORY_KIB` | `19456` | Argon2 memory per new hash, in KiB: 19 MiB. |
| `PASSWORD_HASH_ITERATIONS` | `2` | Iterations for new hashes. |
| `PASSWORD_HASH_PARALLELISM` | `1` | Argon2id parallelism parameter. |
| `PASSWORD_HASH_SALT_LENGTH` | `16` | Salt length in bytes. |
| `PASSWORD_HASH_LENGTH` | `32` | Argon2 hash length in bytes. |
| `PASSWORD_HASH_MAX_CONCURRENCY` | `1` | Maximum simultaneous workers. |
| `PASSWORD_HASH_QUEUE_CAPACITY` | `64` | Queue capacity per worker. |
| `PASSWORD_HASH_VERIFICATION_MAX_MEMORY_KIB` | `65536` | Stored hash memory limit: 64 MiB. |
| `PASSWORD_HASH_VERIFICATION_MAX_ITERATIONS` | `4` | Maximum iterations accepted during verification. |
| `PASSWORD_HASH_VERIFICATION_MAX_PARALLELISM` | `2` | Maximum parallelism accepted during verification. |

Corresponding properties are `memory-kib`, `iterations`, `parallelism`, `salt-length`, `hash-length`, `max-concurrency`, `queue-capacity`, `verification-max-memory-kib`, `verification-max-iterations`, and `verification-max-parallelism` under that prefix.

The default of 19 MiB, two iterations, and parallelism one follows the [OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html) minimum recommendation, with concurrency one to contain total RAM and CPU use. JVM overhead adds to this memory use. Lower costs are allowed for local tuning but reduce resistance to attacks; calibrate before production. This stage includes no benchmark for production hardware.

Configuration accepts memory from `8 * parallelism` KiB up to 262144 KiB, iterations from 1 to 10, parallelism from 1 to 4, salt lengths from 16 to 64 bytes, and hash lengths from 32 to 64 bytes. Verification limits must accommodate generation costs. Concurrency and queue capacity must be positive. Invalid settings prevent startup without displaying the pepper.

## Execution and verification

Argon2 runs lazily on a dedicated bounded elastic scheduler named `password-hashing`, outside event loops. A full queue emits `PasswordHashingException` instead of allowing unbounded work. Cancellation does not guarantee stopping an in-flight hash.

Verification reads the stored result's parameters within configured limits, allowing new-hash cost adjustments without automatically invalidating older hashes. There is no automatic rehash: the future authentication flow decides when to update hashes.

A wrong password or pepper returns `false`. Missing, malformed, unsupported scheme/version, or excessive-cost hashes also return `false` before Argon2 memory allocation. Technical failures emit `shared.exceptions.PasswordHashingException` without a raw cause or secret data. Logs contain only operation, identifier, outcome, and error type; never passwords, pepper, salt, or hashes.

Run `.\mvnw.cmd clean verify` with Java 21 and Docker. Tests cover distinct salts, correct/wrong passwords, changed pepper, interoperability with Spring Argon2id, parameter changes, excessive-cost rejection, execution outside reactive threads, invalid UTF-16, logs, configuration binding, and application bean integration.
