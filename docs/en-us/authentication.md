# Authentication module

[Português (Brasil)](../authentication.md) | **English (US)**

Authentication owns login, session issuance and renewal, rate limiting, and HTTP security. Users owns registration at `POST /api/users/register` and email challenges. The shared reactive `AccountIdentityLookup` contract supplies credential validation and minimal identity state (ID, version, and access status). Argon2id hashes with salt and pepper remain in Users. Only ACTIVE accounts may start sessions; Firebase remains planned for social login.

Each session has a UUID and sequence number assigned by Redis. Each token has an individual jti, kind, account version, issue time, and expiration. The inner JWT is signed using HS256 and encrypted as DIR/A256GCM JWE with independent keys. Access and refresh cookies are HttpOnly, Secure, SameSite=Lax, Path=/ and prefixed __Host-. The HTTP body only contains renewal and expiration times.

The client calls refresh after 10 minutes. Shared Redis uses atomic Lua operations to replace the previous pair, validate sessions, revoke tokens and evict the oldest session when the limit is exceeded. Revoked jtis remain blacklisted until expiration. Account version and status are checked on protected access. Redis failures prevent access.

## Routes

- POST /api/users/register — registration and verification request
- POST /api/authentication/login — login and cookies
- POST /api/authentication/refresh — rotation
- POST /api/authentication/logout — revocation and cookie removal
- GET /api/authentication/sessions — list sessions
- DELETE /api/authentication/sessions/{id} — revoke own session
- GET /api/authentication/users/{userId}/sessions — list a user’s sessions as administrator
- DELETE /api/authentication/users/{userId}/sessions/{sessionId} — revoke a user’s session as administrator
- POST /api/users/deletion/cancellation — request code
- POST /api/users/deletion/cancellation/confirm — verify code and restore prior status

DELETION_SCHEDULED accounts cannot start a normal session. Cancellation codes have a separate purpose, bound to account version, email and user. Validity is 15 minutes, resend interval one minute, 3 requests and 5 attempts per hour. The limit applies to the challenge. After confirmation the user may log in if ACTIVE.

Spring Security WebFlux authenticates JWE cookies through `SecurityWebFilterChain` and propagates the verified session as the reactive security principal. Login uses `ReactiveAuthenticationManager`. Users obtains identity through the shared `CurrentActor` contract and enforces resource ownership. User listing, administrative creation, blocking and unblocking require an administrator. Public registration, login, email verification, password recovery, and cancellation by code are explicit exceptions to session authentication. Refresh uses the refresh cookie and logout accepts an access or refresh session. All other routes require authentication. Cookie CSRF protection requires an exact allowed Origin on authenticated mutations, login, and registration. Public challenges authenticate their purpose by code and are IP-rate-limited. IP limits use the connection address and disregard arbitrary headers. For Render, configure AUTH_TRUSTED_PROXY_CIDRS with verified ingress networks. Only peers in those networks may supply the authorized header (CF-Connecting-IP by default). Render documents Cloudflare protection of this header for public services. The QStash webhook retains signature authentication.

The HTML email confirmation form uses the Spring Security CSRF filter. On `GET /users/verify`, the browser receives an HttpOnly cookie and the form includes a masked token in the hidden `_csrf` field. The POST requires both in addition to the email code. A failed CSRF check returns 403 before the account is confirmed. On HTTPS the `__Host-simubank-csrf` cookie uses Secure, Path=/ and SameSite=Lax.

Cookie-authenticated API writes still require exactly one allowed Origin header, even when the client sends a CSRF token. Public API challenges and webhooks use their own checks and do not require the form token.

## Configuration

| Environment variable | Default |
| --- | --- |
| AUTH_ISSUER / AUTH_AUDIENCE | simubank / simubank-api |
| AUTH_SIGNING_KEY / AUTH_ENCRYPTION_KEY | independent 32-byte Base64 keys |
| AUTH_ACCESS_LIFETIME | 15m |
| AUTH_RENEW_AFTER | 10m |
| AUTH_REFRESH_LIFETIME | 7d |
| AUTH_MAX_SESSION_LIFETIME | 30d |
| AUTH_MAX_ACTIVE_SESSIONS | 3 |
| AUTH_REDIS_URL | redis://localhost:6379 |
| AUTH_ACCESS_COOKIE / AUTH_REFRESH_COOKIE | __Host-simubank-access / __Host-simubank-refresh |
| AUTH_COOKIE_SECURE / AUTH_COOKIE_SAME_SITE | true / Lax |
| AUTH_ALLOWED_ORIGINS | https://localhost |
| AUTH_RATE_MAX_REQUESTS / AUTH_RATE_WINDOW | 20 / 1m |
| AUTH_ADMINISTRATOR_IDS | empty |
| AUTH_TRUSTED_PROXY_CIDRS | empty |
| AUTH_TRUSTED_CLIENT_IP_HEADER | CF-Connecting-IP |

Use HTTPS, shared rediss:// Redis, exact frontend origins, and secrets outside Git in production. For local HTTP explicitly configure names without __Host-, Secure=false and local origin.

Errors include INVALID_TOKEN, EXPIRED_TOKEN, TOKEN_REVOKED, INVALID_CREDENTIALS, EMAIL_NOT_VERIFIED, ACCOUNT_UNAVAILABLE, SESSION_NOT_FOUND, RENEWAL_NOT_DUE, TOO_MANY_ATTEMPTS, ACCESS_DENIED and AUTHENTICATION_UNAVAILABLE.

References: [Nimbus JOSE JWT](https://connect2id.com/products/nimbus-jose-jwt/examples/signed-and-encrypted-jwt), [OWASP Session Management](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html), and [Render client IP guidance](https://render.com/articles/host-pocketbase-on-render).
