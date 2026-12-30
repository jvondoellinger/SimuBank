# SimuBank

[Português (Brasil)](README.md) | **English (US)**

SimuBank aims to represent a **simulated but functional banking system**, with operations and business rules using fictional funds.

The proposed architecture combines **Domain-Driven Design (DDD), Ports and Adapters, Vertical Slice, and Command Pattern** in a modular monolith using Spring Boot and WebFlux.

## Initial documentation

- [Cloud providers and architecture](docs/en-us/cloud-platform.md)
- [Language conventions](docs/en-us/language-conventions.md) · [Português (Brasil)](docs/language-conventions.md)
- [Architecture and module organization](docs/en-us/architecture.md)
- [Feature flow and organization](docs/en-us/features.md)
- [Shared module contracts](docs/en-us/shared.md)
- [Logs and APM with New Relic](docs/en-us/newrelic.md)
- [Transactional email with SendPulse SMTP](docs/en-us/sendpulse.md)
- [Password hashing with Argon2id](docs/en-us/password-hashing.md)
- [Passwords in user features](docs/en-us/users-passwords.md)
- [Authentication module](docs/en-us/authentication.md)
- [Users module core](docs/en-us/users.md)
- [User features and email verification](docs/en-us/users-features.md)
- [User PostgreSQL/R2DBC persistence and logging](docs/en-us/users-persistence.md)
- [Domain dependency boundaries](docs/en-us/domain-boundaries.md)
- [Clients, accounts, payments, statements and privacy](docs/en-us/banking.md)
- [Feature documentation template](docs/en-us/templates/feature.md)

This documentation records the architecture and its conventions. The users module documents describe its implemented core, persistence, and features. Content will be refined in stages after review.

## Pre-merge checks

For PRs targeting `main`, require the GitHub Actions checks `verify` and `Dependency Review` in **Settings → Rules → Rulesets**. The first runs Maven tests, including schedule ownership and HTML response protection, and builds the Docker image. The second requires **Dependency graph** and blocks newly introduced dependencies with high or critical vulnerabilities.

At the end of `verify`, Trivy scans the locally loaded runtime image without publishing it. GitHub Actions retains the `trivy-image` artifact for 14 days. High and critical vulnerabilities appear in the report. Only scanner or report upload errors fail this stage.

In **Settings → Advanced Security**, use CodeQL default setup for Java/Kotlin. Results appear on PRs and under **Security → Code scanning**. CodeQL is advisory.

## Documentation languages

Maintain equivalent versions in Brazilian Portuguese (`pt-BR`) and American English (`en-US`). Portuguese documents remain under `docs/`; English versions are under `docs/en-us/`. Update both versions together when changing a rule or contract. Application identifiers and commits use en-US; pull request titles and descriptions use pt-BR.

