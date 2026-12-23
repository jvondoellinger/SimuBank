# Cloud providers and architecture

[Português (Brasil)](../cloud-platform.md) | **English (US)**

Initial decision on **December 9, 2026**. Hosting and messaging reviewed on **December 23, 2026**.

## Decision and rationale

SimuBank will use the providers below to run its simulated banking system in the cloud. These options were selected as the best fit for the project among the free alternatives evaluated, prioritizing free-tier allowances, managed services, lower operational effort, and visibility into system behavior.

The goal is to operate at no cost within available allowances, without registering a payment card. Render and CloudAMQP were selected to replace Google Cloud Run and Google Cloud Pub/Sub, whose regular free-tier use requires an active Google Cloud billing account. Capacity planning must account for quotas, usage terms, regions, cross-provider traffic, and additional resources; free service does not mean unlimited capacity. The official references below support reassessing the decision as usage and offerings change.

## Provider responsibilities

| Responsibility | Selected provider | SimuBank usage |
| --- | --- | --- |
| Cloud API hosting | **Render** | Run the Spring Boot/WebFlux API as a free Docker-based Web Service with Java 21. |
| Cloud database | **Supabase** | Host PostgreSQL, accessed by the backend through R2DBC. |
| Cloud frontend hosting | **Cloudflare Pages** | Host and distribute the frontend that consumes the API. |
| Cloud cache | **Upstash Redis** | Provide shared caching across API instances. |
| Transactional email | **SendPulse** | Send confirmations and other transactional messages through its REST API over HTTPS in the hosted deployment. |
| Observability and monitoring | **New Relic** | Receive and store telemetry: logs, metrics, and traces; provide queries, dashboards, and alerts. |
| Cloud messaging | **CloudAMQP (RabbitMQ)** | Host the AMQP broker to publish and consume asynchronous events through exchanges, queues, and bindings. |
| Managed saga orchestration | **Cloudflare Workflows** | Coordinate durable steps, retries, and compensation actions for distributed processes. |
| Cloud job scheduling | **Upstash QStash** | Trigger scheduled jobs and HTTP calls to backend routines. |
| Google authentication | **Firebase Authentication** | Authenticate with Google and supply a validated identity for local user creation. |

Supabase supplies PostgreSQL; Firebase is the selected authentication provider. RabbitMQ transports events, Workflows coordinates processes, and QStash triggers scheduled routines. Saga compensations must be defined by the business and implemented by participating operations.

## Service flow

```mermaid
flowchart LR
    Browser[Browser] --> Pages[Cloudflare Pages]
    Pages --> Firebase[Firebase Authentication / Google]
    Pages --> API[API / Render]
    API --> Firebase
    API --> DB[(PostgreSQL / Supabase)]
    API --> Cache[(Upstash Redis)]
    API --> Email[HTTPS API / SendPulse]
    API <--> Events[RabbitMQ / CloudAMQP]
    Saga[Cloudflare Workflows] <--> API
    Jobs[Upstash QStash] --> API
    API --> Telemetry[New Relic]
```

The diagram represents planned integrations. API instances should keep durable state in external services; instance shutdown or creation must not determine the progress of a job or saga.

The deletion job is configured to run in Upstash QStash every hour (`0 * * * *`), calling `POST /internal/users/deletions/process` with a signed JWT and a batch of up to 500. The application rechecks status and each user’s 30-day deadline in the database. Schedule setup and signing key rotation are described in [Physical deletion webhook](users-features.md#physical-deletion-webhook).

## Hosting and messaging

Render Free hosts the backend as a Docker container listening on `0.0.0.0` and the port provided in `PORT`. GitHub deployment must include the application JAR and, when enabled, the New Relic Java agent. The JVM and agent must be sized for the instance's 512 MB, with memory, startup, and load validation.

The Web Service spins down after 15 minutes without inbound traffic and may take about a minute to restart. Local storage is ephemeral. The AMQP consumer processes messages only while the API is running, and publishing to the broker does not wake the Web Service. An HTTP trigger scheduled through QStash may be evaluated to wake the API and process pending messages within free-tier allowances during idle periods. Continuous processing is not guaranteed on this plan. See [Render Docker](https://render.com/hosting/docker) and [Render Free limits](https://render.com/docs/free).

The planned RabbitMQ integration uses Spring AMQP (`AMQPS`), the virtual host and credentials provided by CloudAMQP, reused connections, and exchanges, queues, and bindings defined around domain events. Messages should be persistent where required, with publisher confirms, consumer acknowledgments after durable processing, bounded retries, and Dead Letter Queues. Redelivery requires idempotent consumers. Operations involving PostgreSQL and the broker should consider the Transactional Outbox pattern for reliable publishing. Code and specific policies will be defined during messaging implementation.

Render Free Web Services block SMTP ports 25, 465, and 587. The current SendPulse adapter uses SMTP and requires an HTTP implementation using the same provider's REST API before deploying the email flow. The shared `EmailSender` port remains the contract. See [Render SMTP restrictions](https://render.com/docs/outbound-connections#blocked-ports) and [SendPulse transactional API](https://sendpulse.com/integrations/api/smtp).

To manage the services from Codex, use the [official Render MCP server](https://render.com/docs/mcp-server) with OAuth and the [official CloudAMQP CLI](https://github.com/cloudamqp/cli) with a Customer API key. The [rabbitmqadmin CLI](https://www.rabbitmq.com/docs/management-cli) can manage queues, exchanges, and bindings through the broker's HTTPS API with its own credentials. Keys stay outside the repository.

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
| Render | 750 free instance hours per workspace per month, 512 MB RAM, spin-down after 15 idle minutes, and HTTPS URL. No card required on Free. [Limits](https://render.com/docs/free) and [pricing](https://render.com/pricing). |
| Supabase | A 500 MB database and up to two active Free projects; free projects may pause after one inactive week. [Plans](https://supabase.com/pricing). |
| Cloudflare Pages | 500 monthly Free builds; Functions use Workers allowances. [Limits](https://developers.cloudflare.com/pages/platform/limits/). |
| Upstash Redis | 250 MB, 500,000 monthly commands, and 10 GB monthly bandwidth in the reviewed Free plan. [Pricing](https://upstash.com/pricing/redis). |
| SendPulse SMTP | Up to 12,000 monthly emails in the advertised free SMTP plan. [Pricing](https://sendpulse.com/pricing/smtp). |
| New Relic | 100 GB monthly ingest and one free full-platform user in the reviewed offer. [Pricing](https://newrelic.com/pricing). |
| CloudAMQP RabbitMQ | Free Little Lemur plan with no card, 1 million monthly messages, up to 100 queues, 20 connections, and 10,000 queued messages. Instances without publishing/consuming for two months may be deleted. [Plans](https://www.cloudamqp.com/plans/). |
| Cloudflare Workflows | Included in Workers Free with its own allowances; reference of 3,000 daily steps and invocations shared with Workers. [Pricing](https://developers.cloudflare.com/workflows/reference/pricing/). |
| Upstash QStash | 1,000 daily messages in the reviewed Free plan. [Pricing](https://upstash.com/pricing/qstash). |
| Firebase Authentication | Social sign-in is among the no-cost options; enabling Identity Platform changes applicable quotas and pricing. [Pricing](https://firebase.google.com/pricing) and [plans](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans). |

Free plans will be used without adding payment methods. For social sign-in, Firebase Authentication can run on the Spark plan subject to the applicable authentication mode and quotas.

## Implementation status

This document records the architecture and integration status. The deletion job requires configuration of its external schedule and deployed public URL.

- PostgreSQL/R2DBC migration was integrated through [PR #23](https://github.com/jvondoellinger/SimuBank/pull/23). Hosted connectivity requires the Supabase project's environment settings.
- Current email code uses **SendPulse SMTP**, integrated through [PR #24](https://github.com/jvondoellinger/SimuBank/pull/24), preserving the shared `EmailSender` port. Adapting the SendPulse adapter to the REST API and validating delivery on Render remain pending.
- SLF4J + Log4j2 logging and New Relic agent setup were integrated through [PR #25](https://github.com/jvondoellinger/SimuBank/pull/25), with log forwarding, logging metrics, and tracing enabled in configuration. Hosted ingestion requires the rotated license and connected validation; dashboards and alerts remain to be configured.
- The deletion processing endpoint validates QStash signatures and the 30-day deadline. The job setup script prepares the hourly schedule, which depends on the public Render URL and regional QStash credentials.
- Docker packaging, Render deployment, and RabbitMQ/CloudAMQP integration still need implementation and validation.
- Automatic Google `ACTIVE` registration still needs contracts, an external identity association, and the Firebase flow implementation.
- `Intent` exists; persisted idempotency and its application in features remain pending. Repeated event, job, or saga-step delivery must be handled when those flows are implemented.

Database, SMTP, and service credentials, tokens, and private keys remain outside the repository and reach the backend through secure environment configuration. Sensitive data must not enter logs or telemetry. Domain ports and business rules remain in the domain; concrete integrations belong in module adapters and configuration.
