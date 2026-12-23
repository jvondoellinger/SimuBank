# Cloud providers and architecture

[Português (Brasil)](../cloud-platform.md) | **English (US)**

Decision and reference review date: **December 9, 2026**.

## Decision and rationale

SimuBank will use the providers below to run its simulated banking system in the cloud. These options were selected as the best fit for the project among the free alternatives evaluated, prioritizing free-tier allowances, managed services, lower operational effort, and visibility into system behavior.

The goal is to operate at no cost within available allowances. Capacity planning must account for quotas, usage terms, regions, cross-provider traffic, and additional resources; free service does not mean unlimited capacity. The official references below support reassessing the decision as usage and offerings change.

## Provider responsibilities

| Responsibility | Selected provider | SimuBank usage |
| --- | --- | --- |
| Cloud API hosting | **Google Cloud Run** | Run the Spring Boot/WebFlux API container. |
| Cloud database | **Supabase** | Host PostgreSQL, accessed by the backend through R2DBC. |
| Cloud frontend hosting | **Cloudflare Pages** | Host and distribute the frontend that consumes the API. |
| Cloud cache | **Upstash Redis** | Provide shared caching across API instances. |
| Transactional SMTP email | **SendPulse** | Send email confirmations and other transactional messages. |
| Observability and monitoring | **New Relic** | Receive and store telemetry: logs, metrics, and traces; provide queries, dashboards, and alerts. |
| Cloud messaging | **Google Cloud Pub/Sub** | Publish and consume asynchronous events across processes and integrations. |
| Managed saga orchestration | **Cloudflare Workflows** | Coordinate durable steps, retries, and compensation actions for distributed processes. |
| Cloud job scheduling | **Upstash QStash** | Trigger scheduled jobs and HTTP calls to backend routines. |
| Google authentication | **Firebase Authentication** | Authenticate with Google and supply a validated identity for local user creation. |

Supabase supplies PostgreSQL; Firebase is the selected authentication provider. Pub/Sub transports events, Workflows coordinates processes, and QStash triggers scheduled routines. Saga compensations must be defined by the business and implemented by participating operations.

## Service flow

```mermaid
flowchart LR
    Browser[Browser] --> Pages[Cloudflare Pages]
    Pages --> Firebase[Firebase Authentication / Google]
    Pages --> API[API / Google Cloud Run]
    API --> Firebase
    API --> DB[(PostgreSQL / Supabase)]
    API --> Cache[(Upstash Redis)]
    API --> SMTP[SMTP / SendPulse]
    API <--> Events[Google Cloud Pub/Sub]
    Saga[Cloudflare Workflows] <--> API
    Jobs[Upstash QStash] --> API
    API --> Telemetry[New Relic]
```

The diagram represents planned integrations. API instances should keep durable state in external services; instance shutdown or creation must not determine the progress of a job or saga.

A scheduled deletion routine may invoke processing for due users. The backend still checks status and the full 90-day deadline in the database before deleting records. A job trigger does not authorize early deletion. Frequency, retries, and delivery limits will be defined when integrating QStash.

## User creation through Google

The planned first Google sign-in automatically creates an **already `ACTIVE` user**, using available account data such as email and display name. This represents user identity; it neither creates a banking customer nor fills customer data.

1. The frontend signs in with Google through Firebase Authentication.
2. The backend receives and validates the Firebase ID token for the expected project, including signature, issuer, audience, and expiration.
3. After confirming the Google identity and verified email, the backend associates the external identity with a local UUID and creates the user from validated data with `ACTIVE` status.
4. Later sign-ins reuse that link. Sign-in must neither duplicate users nor automatically reactivate blocked, inactive, or deletion-scheduled users. Linking an existing local account requires an explicit rule.

Automatic active status belongs to registration through a validated Google identity. Current email registration continues to create `PENDING` users and requires code confirmation. Local passwords retain their Argon2id policy; Google integration must not fabricate a local password.

References: [Google sign-in with Firebase](https://firebase.google.com/docs/auth/web/google-signin) and [backend ID token verification](https://firebase.google.com/docs/auth/admin/verify-id-tokens).

## Free-tier criteria

These figures are a reference reviewed on this document's date, not configured or reserved quotas for this project.

| Provider | Reference considered |
| --- | --- |
| Cloud Run | Request-based allowances include 2 million requests, 180,000 vCPU-seconds, and 360,000 GiB-seconds monthly under the stated terms. [Pricing](https://cloud.google.com/run/pricing). |
| Supabase | A 500 MB database and up to two active Free projects; free projects may pause after one inactive week. [Plans](https://supabase.com/pricing). |
| Cloudflare Pages | 500 monthly Free builds; Functions use Workers allowances. [Limits](https://developers.cloudflare.com/pages/platform/limits/). |
| Upstash Redis | 250 MB, 500,000 monthly commands, and 10 GB monthly bandwidth in the reviewed Free plan. [Pricing](https://upstash.com/pricing/redis). |
| SendPulse SMTP | Up to 12,000 monthly emails in the advertised free SMTP plan. [Pricing](https://sendpulse.com/pricing/smtp). |
| New Relic | 100 GB monthly ingest and one free full-platform user in the reviewed offer. [Pricing](https://newrelic.com/pricing). |
| Pub/Sub | First 10 GiB monthly Message Delivery Basic throughput per billing account; storage and data transfer have separate rules. [Pricing](https://cloud.google.com/pubsub/pricing). |
| Cloudflare Workflows | Included in Workers Free with its own allowances; reference of 3,000 daily steps and invocations shared with Workers. [Pricing](https://developers.cloudflare.com/workflows/reference/pricing/). |
| Upstash QStash | 1,000 daily messages in the reviewed Free plan. [Pricing](https://upstash.com/pricing/qstash). |
| Firebase Authentication | Social sign-in is among the no-cost options; enabling Identity Platform changes applicable quotas and pricing. [Pricing](https://firebase.google.com/pricing) and [plans](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans). |

Billing accounts and plans are configured per service. Cloud Run or Pub/Sub allowances do not make those products available in a Firebase project restricted to Spark. Combining these services in the same Google Cloud project requires accounting for the applicable Firebase billing plan.

## Implementation status

This document records decisions and future behavior. It does not provision services, add credentials, or enable authentication, caching, messaging, sagas, scheduling, or telemetry exports.

- PostgreSQL/R2DBC migration was integrated through [PR #23](https://github.com/jvondoellinger/SimuBank/pull/23). Hosted connectivity requires the Supabase project's environment settings.
- Current email code uses **SendPulse SMTP**, integrated through [PR #24](https://github.com/jvondoellinger/SimuBank/pull/24), preserving the shared `EmailSender` port. Hosted delivery requires provider account credentials and an authorized sender.
- SLF4J + Log4j2 logging and New Relic agent setup were integrated through [PR #25](https://github.com/jvondoellinger/SimuBank/pull/25), with log forwarding, logging metrics, and tracing enabled in configuration. Hosted ingestion requires the rotated license and connected validation; dashboards and alerts remain to be configured.
- Automatic Google `ACTIVE` registration still needs contracts, an external identity association, and the Firebase flow implementation.
- `Intent` exists; persisted idempotency and its application in features remain pending. Repeated event, job, or saga-step delivery must be handled when those flows are implemented.

Database, SMTP, and service credentials, tokens, and private keys remain outside the repository and reach the backend through secure environment configuration. Sensitive data must not enter logs or telemetry. Domain ports and business rules remain in the domain; concrete integrations belong in module adapters and configuration.
