# Simulated banking domain

[Português (Brasil)](../banking.md) | **English (US)**

## Identity and privacy

Users owns access identity. Clients represents an adult individual, with one client per user, a unique immutable CPF, full name, birth date and Brazilian address. ViaCEP validates postal codes and available postal fields. Building number and complement are self-declared. CPF, name, email and address must stay out of logs, integration events and Stripe metadata. Events use minimal owner references and the supplied transaction description when needed by statements. The outbox payload is temporary and is erased on delivery or permanent deletion.

Changes require a code delivered to the verified email address. Each challenge is bound to the exact request and version, expires and limits attempts. Confirmation requires an authenticated session.

## Deletion and retention

Articles 6, 12, 15, 16 and 18 of the [LGPD](https://planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709compilado.htm) address minimization, anonymization, ending processing and specific retention grounds. The 30-day cancellation window is a SimuBank policy.

Articles 1 and 67 of [BCB Circular 3,978/2020](https://normativos.bcb.gov.br/Lists/Normativos/Attachments/50905/Circ_3978_v5_L.pdf) establish a minimum ten-year retention period for specified records of institutions authorized to operate by the Central Bank of Brazil. The current scope is a virtual-balance simulator with test-mode payments. Sector-specific obligations must be reassessed if the operating model changes.

Article 15 of the [Brazilian Civil Rights Framework for the Internet](https://planalto.gov.br/ccivil_03/_ato2011-2014/2014/lei/l12965.htm) requires six months of access-log retention for qualifying application providers operating as legal entities in an organized, professional and economic activity. Applicability depends on the SimuBank operating model, including real developer support. Mandatory access logs need dedicated purpose, access controls and retention.

After permanent deletion, the banking flow requires:

- Revoke sessions and erase client data, CPF, addresses without other owners and verification challenges.
- Close the virtual account, cancel scheduled payments and prevent new transactions.
- Resolve pending operations idempotently and remove identifiers, personal descriptions and reidentification links from history. Erase data lacking a lawful retention basis if effective anonymization cannot be demonstrated.
- Retain only legally required records or effectively anonymized records for legitimate purposes. Define retention periods and restricted access for specific legal grounds.
- Cover queues, copies and backups under their expiration policies, and prevent restoration from reprocessing erased data.
- Map Stripe and other processors. Real developer support has its own purpose and policy.

These are technical privacy requirements. Legal and operational assessment must cover actual data processing, including logs, backups, vendors and applicable retention obligations.

## Payments, accounts and statements

Accounts owns virtual BRL balances, journal entries, reservations, internal transfers and scheduled payments. Money uses integer minor units. Payments uses Stripe sandbox with a Strategy per payment method and availability based on account, currency and country. Only test keys and test events are accepted.

Card roulette assigns one expected success and one expected decline to every pair of valid attempts per account, in randomized order. Actual provider results prevail. Official test identifiers replace real card data.

Statements projects payment and ledger events, with status, time, method, amount and refunds. Events must be idempotent and versioned. Stripe webhook authentication uses raw-body signature verification, timestamp validation, rotating signing secrets and origin verification. Structured logs record identifiers and transitions without sensitive data.

Real developer support is a separate, initially disabled endpoint returning a configured Stripe Payment Link.

## Adding a payment method

The worker creates an immutable `PaymentIntent` with the payment UUID, method, monetary amount and, only for simulated cards, the persisted expected outcome. Customer details and settlement state stay outside the intent. The roulette outcome is decided before dispatch. Retries reuse that outcome and the idempotency key.

1. Declare the method in `Payment.Method` and create a dedicated class implementing `PaymentStrategy` in `adapters.stripe`. Register it as a Spring component. `PaymentStrategies` requires exactly one implementation per method at startup.
2. Implement `method()`, `enabled()` and `start(PaymentIntent)`. Availability combines the method setting with the presence of a test key. The worker routes each intent by method. Disabling a method prevents new requests and preserves retries for accepted payments.
3. Define method-specific parameters in the strategy. `StripeCheckout` builds sessions with exclusions selected by the strategy. `StripeCard` confirms the selected test card. For a different protocol, create a dedicated collaborator. `StripeSandboxGateway` handles transport, authentication, timeouts and idempotency. `StripePaymentProvider` resolves the actual method, issues refunds and closes unfinished operations.
4. Cover availability, outgoing form fields and results in `PaymentStrategiesTest` using a simulated transport. Keep statement projections, reservations and settlement in the existing payment flow.

## Module integration

Business modules depend exclusively on Shared. Events recorded in the originating transaction are delivered through Spring events via an R2DBC outbox. Consumers tolerate duplicate and out-of-order delivery. Durations, attempts, intervals, limits and credentials are environment-configurable.

## Technical references

- [Stripe testing](https://docs.stripe.com/testing)
- [Payment method support](https://docs.stripe.com/payments/payment-methods/payment-method-support)
- [Stripe webhooks](https://docs.stripe.com/webhooks)
- [ViaCEP](https://viacep.com.br/)
- [Spring Modulith events](https://docs.spring.io/spring-modulith/reference/events.html)

## API and configuration

Money inputs and outputs use BRL minor units. Authenticated writes require the session cookie and an allowed origin configured in Authentication.

| Operation | Route |
| --- | --- |
| Register client | `POST /api/clients` |
| Read client | `GET /api/clients/me` |
| Request change | `POST /api/clients/me/changes` |
| Confirm change | `POST /api/clients/me/changes/{id}/confirm` |
| Read balance | `GET /api/accounts/me` |
| Internal transfer | `POST /api/accounts/me/transfers` |
| Create payment or deposit | `POST /api/payments` |
| Read available methods | `GET /api/payments/methods` |
| Read payment | `GET /api/payments/{id}` |
| Request full refund | `POST /api/payments/{id}/refund` |
| Read statement | `GET /api/statements?page=0&size=20` |
| Read status history | `GET /api/statements/{reference}/history` |
| Schedule operation | `POST /api/accounts/me/scheduled-payments` |
| List schedules | `GET /api/accounts/me/scheduled-payments` |
| Read schedule | `GET /api/accounts/me/scheduled-payments/{id}` |
| Cancel pending schedule | `DELETE /api/accounts/me/scheduled-payments/{id}` |
| Developer support link | `GET /api/support/developer` |
| Stripe events | `POST /internal/payments/stripe/webhook` |

For peer Pix, immediate internal transfers and scheduled internal transfers, send a recipient such as `"recipient": {"type":"EMAIL","value":"person@example.com"}`. Use `CPF` for a registered CPF, `EMAIL` for the verified email or `PHONE` for the phone returned as `phone` by `GET /api/accounts/me`. Each account gets a unique simulated number with area code 00. It does not receive SMS. The server resolves the active beneficiary before saving the operation. Schedules retain the resolved account even when the email changes. Legacy callers may send `destinationAccount` (account UUID) instead of `recipient`. Sending both is invalid.

Each recipient key extends `RecipientKey<T>`. The resolver uses `instanceof` to select the lookup and rejects unknown types, invalid values, self-transfers and inactive beneficiaries. `RANDOM` takes the unique UUID from `randomKey` in `GET /api/accounts/me`. It is independent of the account ID. All key types share the same Pix flow.

Payment creation, transfers and schedules require a UUID idempotency reference. Reusing it with different parameters conflicts. Scheduled internal transfers execute automatically when due. Stripe payments initiate when due, and Pix and other methods that require user action return a Checkout URL and await provider confirmation.

The queried Brazilian sandbox offers credit cards, debit cards, Pix and Apple Pay. `DYNAMIC_CHECKOUT` discovers other eligible non-card methods enabled for BRL. The roulette applies to `CARD`, `CREDIT_CARD` and `DEBIT_CARD` strategies using the same per-account pair. Digital wallets use test-mode Checkout and depend on device and method eligibility. Boleto and Google Pay are configurable strategies disabled until enabled in the Dashboard. Wallet availability also depends on the customer's browser. The actual confirmed method is recorded. Other methods must be eligible for BRL and enabled for the account. Boleto refunds are unavailable through Stripe's regular card/Pix refund API. Developer support uses a separate Payment Link.

Principal settings in `application.properties` include `banking.clients.*`, `banking.events.*`, `banking.payments.stripe.*` (`STRIPE_SANDBOX_API_KEY`, API version, timeout, checkout URLs), `banking.payments.methods.*`, `banking.payments.roulette.*`, `banking.payments.worker.*`, `banking.schedules.*`, `banking.support.*` and `authentication.stripe-webhook.*` (signing keys, allowed IPs, timestamp tolerance and request size limit).

The default provider retry window is 20 hours, within [Stripe API v1 idempotency key retention](https://docs.stripe.com/api/idempotent_requests). Operations outside the window enter `REVIEW_REQUIRED` for reconciliation. `spring.task.scheduling.pool.size` controls the independent worker threads.

## Peer Pix in the sandbox

Peer Pix uses a [Stripe PaymentIntent](https://docs.stripe.com/payments/pix/accept-a-payment?payment-ui=direct-api) in BRL with synthetic billing details. It requires a test key, enabled Pix payments, and the signed webhook described below. Internal transfers still use the sender's balance via `POST /api/accounts/me/transfers`.

1. Send `POST /api/payments/pix` with `idempotencyKey` (UUID), `amount` (cents), optional `description`, and `recipient` for a direct payment. Omit both recipient fields to create a shareable request. Reuse a key only for retries.
2. The `202` response identifies the payment. Poll `GET /api/payments/{id}` until `REQUIRES_ACTION`. Share `qrCodeUrl` (PNG) or `copyPaste` until `expiresAt`. Use `actionUrl` to simulate payment with Stripe. Only authenticated participants can view the payment or cancel it via `DELETE /api/payments/pix/{id}` while it is `PENDING` or `REQUIRES_ACTION`.
3. A verified `payment_intent.succeeded` credits the beneficiary even when offline. See `GET /api/statements` and `GET /api/statements/{reference}/history`. The `PaymentStatusChanged` event reports the deposit and, for identified sends, records `EXTERNAL_OUT` for the initiator without debiting their balance. A person paying a shared code outside the application is not identified as a user.
4. The backend checks expiration at settlement and periodically closes expired charges (`banking.payments.pix.expiry-interval`, default 30 s). Cancellation and confirmation contend for the same lock. Late confirmations after failure, cancellation, or expiration never credit the account. Check sandbox discrepancies before any manual reconciliation.

## Stripe webhook setup

Once the public HTTPS API is available, create a sandbox endpoint in Stripe Workbench at `/internal/payments/stripe/webhook`. Subscribe to `payment_intent.succeeded`, `payment_intent.payment_failed`, `payment_intent.processing`, `payment_intent.requires_action`, `payment_intent.canceled`, `checkout.session.completed`, `checkout.session.async_payment_succeeded`, `checkout.session.async_payment_failed`, `checkout.session.expired`, `charge.refunded`, `charge.dispute.created`, `charge.dispute.closed` and `refund.failed`. Store the signing secret as `STRIPE_WEBHOOK_CURRENT_KEY` in the runtime secret storage, and use `STRIPE_WEBHOOK_NEXT_KEY` during rotation. Configure trusted proxies and client IP headers for the deployed Render topology, and validate the [official IP list](https://stripe.com/files/ips/ips_webhooks.json). Test signatures, replay idempotency and a complete asynchronous transaction after deployment.

Use a limited-permission sandbox key. The independent real developer support link is an explicitly enabled HTTPS `buy.stripe.com` URL.

## Scheduled job execution

QStash calls `POST /internal/accounts/scheduled-payments/process` every two minutes and `POST /internal/users/deletions/process` hourly. Both require `Upstash-Signature` with configured current and next signing keys and exact URLs. This represents 744 daily triggers before retries, within the reviewed free quota.

Future deadlines remain in PostgreSQL. On webhook receipt, the worker publishes eligible UUIDs to durable queues `simubank.jobs.scheduled-payment.v1` and `simubank.jobs.user-deletion.v1`, confirms publications, and processes each message. Acknowledgment follows transactional completion. Selection and eligibility checks support safe redelivery and respect cancellations. Invalid messages go to `.dead`; transient failures are requeued. The worker batch and deadline are configurable, and the queue remains available for the next trigger.

Configure `CLOUDAMQP_URL` with the broker AMQPS URL or use the local Compose RabbitMQ. After deploying the API, configure `QSTASH_TOKEN`, `QSTASH_CURRENT_SIGNING_KEY`, `QSTASH_NEXT_SIGNING_KEY`, `QSTASH_DELETION_WEBHOOK_URL`, and `QSTASH_SCHEDULED_PAYMENTS_WEBHOOK_URL`. Run `scripts/configure-deletion-job.ps1` and `scripts/configure-scheduled-payment-job.ps1`. `QSTASH_SCHEDULED_PAYMENTS_CRON` controls frequency. Workers use on-demand virtual threads and reactive database and payment operations.
