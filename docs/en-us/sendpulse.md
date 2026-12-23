# Transactional email with SendPulse SMTP

[Português (Brasil)](../sendpulse.md) | **English (US)**

## Contract and implementation

`shared.email.EmailSender.send(EmailMessage)` still returns `Mono<Void>`. The adapter is `shared.adapters.email.sendpulse.SendPulseEmailSender`, replacing SimpleMail HTTP delivery. Other modules keep using the same port and composing provider-independent messages.

The constructor receives `SendPulseProperties`, `JavaMailSender`, and the SMTP scheduler. `SendPulseConfiguration` builds the sender and scheduler from the typed configuration object. Each send creates a UTF-8 MIME message with plain-text and HTML alternatives; HTML content and attributes are escaped. Subject, body, application URL, and action come from `EmailMessage`. Messages without links remain supported.

The implementation uses Spring Mail/Jakarta Mail. SMTP is blocking: message construction and sending are deferred until subscription and run on a dedicated bounded elastic scheduler, outside WebFlux threads. Production code uses neither `block()` nor manual `subscribe()`.

## Planned deployment on Render

The current adapter uses SMTP, as documented here. Render's Free plan blocks ports 25, 465, and 587. Before deploying email registration to Render, delivery through the [SendPulse REST API](https://sendpulse.com/integrations/api/smtp) over HTTPS must be implemented, preserving the `EmailSender` contract and sanitized failures and logs. See the [cloud architecture](cloud-platform.md) and [Render restrictions](https://render.com/docs/outbound-connections#blocked-ports).

## Environment configuration

| Variable | Behavior |
| --- | --- |
| `SENDPULSE_SMTP_HOST` | Public default `smtp-pulse.com`; confirm the account settings in the provider dashboard. |
| `SENDPULSE_SMTP_PORT` | Default `587`. |
| `SENDPULSE_SMTP_USERNAME` | Required SMTP login, no default. |
| `SENDPULSE_SMTP_PASSWORD` | Required SMTP password, no default. |
| `SENDPULSE_SENDER_EMAIL` | Required sender authorized in SendPulse, no default. |
| `SENDPULSE_SMTP_SECURITY` | Default `STARTTLS`; `TLS` uses implicit TLS, typically on port 465. |
| `SENDPULSE_SOCKET_TIMEOUT` | Connection, read, and write timeout; default `5s`, within the SMTP client's positive millisecond range. |
| `SENDPULSE_DELIVERY_TIMEOUT` | Publisher deadline including queue time; default `15s`. |
| `SENDPULSE_MAX_CONCURRENCY` | Maximum SMTP workers, default `2`. |
| `SENDPULSE_QUEUE_CAPACITY` | Per-worker queue limit, default `64`. |

Properties use `shared.email.sendpulse`. Credentials and sender are required at startup, with validation errors that omit their values. `SendPulseProperties.toString()` only indicates redacted content. Old `SIMPLEMAIL_*` variables do not configure the new adapter. `.env.example` contains placeholders only. Java receives values through its environment or IDE settings and does not automatically load `.env`.

Copy host, port, login, and password from your account's SMTP section. The sender must be authorized. Verify domain authentication and plan limits in the dashboard. References: [SendPulse SMTP configuration](https://sendpulse.com/knowledge-base/smtp/smtp-sendpulse-phpmailer), [sender setup](https://sendpulse.com/knowledge-base/smtp/setup-smtp-server), and [SMTP limits](https://sendpulse.com/knowledge-base/smtp/limits).

## TLS, logs, and failures

`STARTTLS` requires TLS negotiation and fails if it cannot be established. `TLS` starts with an encrypted connection. Both verify server identity using JVM trust, without accepting arbitrary certificates. `NONE` is restricted to loopback test servers; remote plaintext configuration is rejected.

SMTP AUTH remains enabled. Session and authentication debugging are disabled. Logs omit login, password, sender, recipient, code, links, and content. SLF4J + Log4j2 record start, acceptance, failure, and cancellation with an operation ID. Raw SMTP errors and causes are not propagated in `EmailDeliveryException`.

Completion means SMTP server acceptance, not confirmed inbox delivery. Authentication, TLS, connection, timeout, and sending failures use `EmailDeliveryException`, mapped by features to a sanitized `503`. There is no automatic retry. Cancellation or timeout cannot guarantee undoing a message already accepted by the server, so the adapter does not silently resend it.

## Verification and scope

Run `.\mvnw.cmd clean verify` with Java 21 and Docker. GreenMail provides authenticated, isolated loopback SMTP and Testcontainers provides PostgreSQL. Tests cover UTF-8 MIME, text/HTML, escaping, confirmation links, generic messages, authentication/TLS failures, sanitized logs, execution outside the event loop, queued cancellation, timeouts, and secure configuration. HTTP verification still validates codes received through local SMTP.

Tests do not contact SendPulse or deliver real email. An activated account, SMTP credentials, and authorized sender are needed to validate hosted delivery. Email registration still creates `PENDING` users until code confirmation; future Google sign-in remains a separate integration.
