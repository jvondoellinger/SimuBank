# SimuBank

**Português (Brasil)** | [English (US)](README.en-US.md)

O SimuBank tem como proposta representar um **sistema bancário simulado, mas funcional**, com operações e regras de negócio executadas sobre valores fictícios.

A arquitetura proposta combina **Domain-Driven Design (DDD), Ports and Adapters, Vertical Slice e Command Pattern**, em um monólito modular com Spring Boot e WebFlux.

## Documentação inicial

- [Provedores e arquitetura de nuvem](docs/cloud-platform.md)
- [Convenções de idioma](docs/language-conventions.md) · [English (US)](docs/en-us/language-conventions.md)
- [Arquitetura e organização dos módulos](docs/architecture.md)
- [Fluxo e organização de uma feature](docs/features.md)
- [Contratos do módulo compartilhado](docs/shared.md)
- [Logs e APM com New Relic](docs/newrelic.md)
- [E-mail transacional com SendPulse SMTP](docs/sendpulse.md)
- [Hash de senhas com Argon2id](docs/password-hashing.md)
- [Senhas nas features de usuários](docs/users-passwords.md)
- [Módulo de autenticação](docs/authentication.md)
- [Core do módulo de usuários](docs/users.md)
- [Features de usuários e confirmação de e-mail](docs/users-features.md)
- [Persistência PostgreSQL/R2DBC e logs de usuários](docs/users-persistence.md)
- [Limites de dependências do domínio](docs/domain-boundaries.md)
- [Clientes, contas, pagamentos, extratos e privacidade](docs/banking.md)
- [Modelo de documentação de feature](docs/templates/feature.md)

Esta documentação registra a arquitetura e suas convenções. Os documentos do módulo de usuários descrevem o core, a persistência e as features implementadas. O conteúdo será refinado em etapas, após revisão.

## Verificações antes do merge

Para integrar um PR à `main`, exija os checks `verify` e `Dependency Review` do GitHub Actions em **Settings → Rules → Rulesets**. O primeiro executa os testes Maven, incluindo o isolamento dos agendamentos por titular e a proteção das respostas HTML, e valida a imagem Docker. O segundo exige o **Dependency graph** ativo e bloqueia novas dependências com vulnerabilidades de severidade alta ou crítica.

No fim de `verify`, o Trivy analisa a imagem Docker final carregada localmente, sem publicá-la. O artefato `trivy-image` fica disponível por 14 dias no GitHub Actions. Vulnerabilidades altas e críticas aparecem no relatório. Apenas falhas na execução do Trivy ou no envio do relatório reprovam essa etapa.

Em **Settings → Advanced Security**, use a configuração padrão do CodeQL para Java/Kotlin. Os resultados aparecem nos PRs e em **Security → Code scanning**. O CodeQL é informativo.

## Idiomas da documentação

Mantenha versões equivalentes em português brasileiro (`pt-BR`) e inglês americano (`en-US`). Os documentos em português permanecem em `docs/`; as versões em inglês ficam em `docs/en-us/`. Ao mudar uma regra ou contrato, atualize as duas versões juntas. Identificadores da aplicação e commits usam en-US; títulos e descrições dos PRs usam pt-BR.

