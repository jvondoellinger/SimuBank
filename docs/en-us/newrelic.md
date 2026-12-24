# Logs and APM with New Relic

[Português (Brasil)](../newrelic.md) | **English (US)**

## Configuration

The `newrelic` Maven profile in `application` downloads the official Java agent, pinned to `9.6.0`. It extracts only `newrelic.jar` and copies sanitized configuration from `application/newrelic/newrelic.yml` into `application/target/newrelic/`.

The agent stays outside `BOOT-INF/lib` and must be attached with `-javaagent`. A Maven dependency alone does not instrument the JVM. The normal build remains available without an agent. Preparing its files does not activate export during normal tests.

SLF4J + Log4j2 remain in place. Configuration enables log forwarding, logging metrics, and distributed tracing. APM and JVM metrics depend on supported instrumentation; dashboards, alerts, and Render infrastructure monitoring still need separate configuration.

## Environment variables

| Variable | Purpose |
| --- | --- |
| `NEW_RELIC_LICENSE_KEY` | Rotated ingest license; required when starting with the agent, no default. |
| `NEW_RELIC_APP_NAME` | APM name; reference `SimuBank`, also set in YAML. |
| `NEW_RELIC_APPLICATION_LOGGING_ENABLED` | Logging integration; reference `true`. |
| `NEW_RELIC_APPLICATION_LOGGING_FORWARDING_ENABLED` | Log forwarding; reference `true`. |
| `NEW_RELIC_APPLICATION_LOGGING_FORWARDING_MAX_SAMPLES_STORED` | Per-minute sample limit; reference `1000`. Additional logs may be sampled. |

User keys administer or query New Relic APIs and are not required in this application. Supply the license through the process environment, IDE run configuration, or deployment secret storage. Keep it out of YAML, the POM, JVM arguments, and versioned files. Keys shared in chat are not included.

The agent reads these variables directly, outside Spring. `.env.example` contains placeholders; launchers do not automatically load `.env`. They check for a license without displaying its value.

## Build and launch

From the root, with Java 21 and the database, SMTP, pepper, and verification environment configured:

```powershell
.\mvnw.cmd -Pnewrelic -pl application -am package -DskipTests
.\scripts\run.ps1 -NewRelic
```

Linux/macOS:

```sh
./mvnw -Pnewrelic -pl application -am package -DskipTests
./scripts/run.sh --newrelic
```

Without `-NewRelic` or `--newrelic`, launchers start the application without attaching an agent. Remaining arguments are forwarded to the application.

In IntelliJ, add absolute paths to VM options:

```text
-javaagent:<directory>/application/target/newrelic/newrelic.jar
-Dnewrelic.config.file=<directory>/application/target/newrelic/newrelic.yml
```

Configure the license in that run configuration's environment, not as an argument.

## Sensitive data and ingest

Agent diagnostics go to stdout. Auditing, request parameter capture, MDC/ThreadContext forwarding, and local decoration are disabled. Request/response headers and message parameters are excluded from attributes. SQL stays obfuscated and explain plans are disabled. Browser auto-instrumentation is disabled for this API.

These settings complement existing sanitization: application logs must still omit credentials, passwords, codes, confirmation links, emails, and banking data. Account-level settings may override local settings and must follow the same policy.

The sample limit neither guarantees every log is collected nor caps account charges. Use one forwarding path into New Relic; another collector exporting the same lines would duplicate them.

## Verify incoming data

1. Configure the rotated license and start with the agent.
2. Check stdout for initialization and application registration without enabling auditing.
3. Read an existing user or use another read operation that produces an adapter log.
4. Find `SimuBank` in **APM & services**. In **Logs**, filter `entity.name = 'SimuBank'`.
5. Query `SELECT count(*) FROM Log WHERE entity.name = 'SimuBank' SINCE 15 minutes ago` in NRQL.

If data is missing, check license/environment, account region, outbound HTTPS, actual agent attachment, and account forwarding settings. Avoid creating or deleting records merely to test logging.

## Trace requests and bottlenecks

API responses carry `X-Request-Id`. Use it to find the matching `HTTP` entry and operation logs. Entries include the route template, HTTP status, and `durationMs`. Timer logs include the module or integration, fixed operation name, outcome, and error type on failures. Metric dimensions use bounded operation names and outcomes.

An authenticated administrator can query `/actuator/metrics` with their access cookie. Use `/actuator/metrics/http.server.requests` for HTTP latency and `/actuator/metrics/simubank.operation.duration?tag=component:stripe` for Stripe operations. The list also includes JVM and Spring-instrumented integration metrics. `/actuator/health` exposes aggregate health only.

With the agent running, operation timers appear in New Relic as `Custom/SimuBank/<component>/<operation>/<outcome>`. In **APM & services**, use transactions to locate slow routes. In **Logs**, search for the request ID to trace a request. The application name identifies the local or hosted environment.

## Validation and scope

`.\mvnw.cmd -Pnewrelic clean verify` runs the suite and `NewRelicPackagingIT`: separate packaging, credential-free configuration, and real Java 21 loading with the agent explicitly disabled. That subprocess removes inherited New Relic variables and Java options. Tests neither use environment keys nor send telemetry.

Offline validation does not prove account ingestion. APM/Logs confirmation requires the rotated license and connected execution.

A Render container will need the application JAR, `newrelic.jar`, YAML, and JVM options. Deployment must consider outbound HTTPS, agent memory usage within the available 512 MB, idle spin-down, and process shutdown. Render deployment and infrastructure integration remain pending.

References: [agent 9.6.0](https://docs.newrelic.com/docs/release-notes/agent-release-notes/java-release-notes/java-agent-960/), [installation](https://docs.newrelic.com/docs/apm/agents/java-agent/installation/java-agent-installation-app-servers/), [logs in context](https://docs.newrelic.com/docs/logs/logs-context/java-configure-logs-context-all/), [configuration](https://docs.newrelic.com/docs/apm/agents/java-agent/configuration/java-agent-configuration-config-file/), and [key types](https://docs.newrelic.com/docs/apis/intro-apis/new-relic-api-keys/).
