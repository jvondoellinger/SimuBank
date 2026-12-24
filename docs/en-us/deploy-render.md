# Deploy to Render

[Português (Brasil)](../deploy-render.md) | **English (US)**

The API and workers run in the same Docker Web Service. `render.yaml` sets the Free plan, Render-provided port, and deployment after checks pass on `main`. The Docker build separates Maven dependencies, compilation, and Spring Boot layers from the distroless Java 21 runtime. The process runs as an unprivileged user. The New Relic agent lives in `/opt/newrelic` and receives its license through the environment.

## Initial configuration

1. Connect the repository to the Render workspace and create the service using the Blueprint. Supply every `sync: false` value as runtime configuration.
2. Configure Supabase PostgreSQL TLS URLs and database credentials. Use the session pooler for IPv4 connectivity. Preserve the existing password pepper when the database already has users. Configure Redis with `rediss://` and CloudAMQP with `amqps://`.
3. Configure the verified sender and SendPulse REST Client ID and Client Secret. Use SMTP for local development when needed. Configure the New Relic ingest license.
4. Use the assigned HTTPS service URL for `USERS_PUBLIC_BASE_URL` and QStash destinations. Set the real frontend origins and HTTPS Stripe Checkout return URLs. Verify ingress proxies before configuring `AUTH_TRUSTED_PROXY_CIDRS`.
5. Create the Stripe webhook in the sandbox, set its signing key, and verify a delivery from Stripe. Keep `DEVELOPER_SUPPORT_ENABLED=false`.
6. Save QStash signing keys on Render. With `QSTASH_TOKEN` in the operator environment, run `scripts/configure-deletion-job.ps1` and `scripts/configure-scheduled-payment-job.ps1`. Verify one signed external delivery per route.

Render probes `/actuator/health/liveness`. Check `/actuator/health` for aggregate dependency status. Verify email, login, sessions, sandbox payments, both jobs, and New Relic telemetry against the public URL before opening registration.

QStash webhooks require a source IP from `QSTASH_WEBHOOK_ALLOWED_CIDRS` and a valid signature. The Blueprint includes the current IPv4 list. Refresh the list from the [official Upstash endpoint](https://api.upstash.com/v2/qstash/ipv4) when addresses change, then verify one delivery per job after deployment.

```sh
docker build -t simubank:local .
```

References [Docker on Render](https://render.com/docs/docker), [Blueprint](https://render.com/docs/blueprint-spec), and [SMTP restrictions](https://render.com/docs/outbound-connections).
