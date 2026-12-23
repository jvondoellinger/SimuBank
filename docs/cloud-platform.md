# Provedores e arquitetura de nuvem

**Português (Brasil)** | [English (US)](en-us/cloud-platform.md)

Data da decisão e da consulta às referências: **9 de dezembro de 2026**.

## Decisão e motivação

O SimuBank adotará os provedores abaixo para colocar o sistema bancário simulado em nuvem. A escolha foi feita considerando essas opções como as mais adequadas ao projeto entre as alternativas gratuitas avaliadas, com prioridade para os limites do free tier, serviços gerenciados, menor trabalho operacional e possibilidade de acompanhar o funcionamento do sistema.

A meta é operar gratuitamente dentro das cotas disponíveis. Franquias, condições de uso, região, tráfego entre provedores e recursos adicionais precisam entrar no dimensionamento; gratuidade não representa capacidade ilimitada. As referências oficiais abaixo permitem revisar essa decisão quando o volume ou as ofertas mudarem.

## Responsabilidades dos provedores

| Responsabilidade | Provedor escolhido | Uso no SimuBank |
| --- | --- | --- |
| API em nuvem | **Google Cloud Run** | Executar o container da API Spring Boot/WebFlux. |
| Banco de dados em nuvem | **Supabase** | Hospedar PostgreSQL, com acesso do backend por R2DBC. |
| Frontend em nuvem | **Cloudflare Pages** | Hospedar e distribuir o frontend, que consumirá a API. |
| Cache em nuvem | **Upstash Redis** | Oferecer cache compartilhado entre instâncias da API. |
| E-mail transacional por SMTP | **SendPulse** | Enviar confirmações de e-mail e outras mensagens transacionais. |
| Observabilidade e monitoramento | **New Relic** | Receber e armazenar telemetria: logs, métricas e traces; disponibilizar consultas, dashboards e alertas. |
| Mensageria em nuvem | **Google Cloud Pub/Sub** | Publicar e consumir eventos assíncronos entre processos e integrações. |
| Orquestração gerenciada de sagas | **Cloudflare Workflows** | Coordenar etapas duráveis, retentativas e ações de compensação de processos distribuídos. |
| Agendamento de jobs em nuvem | **Upstash QStash** | Disparar jobs e chamadas HTTP agendadas para rotinas do backend. |
| Autenticação com Google | **Firebase Authentication** | Autenticar com Google e fornecer a identidade validada para criar o usuário local. |

O Supabase fornece o banco PostgreSQL; a autenticação escolhida é Firebase. Pub/Sub transporta eventos, Workflows coordena processos e QStash dispara rotinas agendadas. As compensações de uma saga precisam ser definidas pelo negócio e implementadas nas operações participantes.

## Fluxo entre os serviços

```mermaid
flowchart LR
    Browser[Navegador] --> Pages[Cloudflare Pages]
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

O diagrama representa integrações planejadas. As instâncias da API devem manter o estado durável nos serviços externos; o encerramento ou a criação de uma instância não deve controlar o andamento de um job ou saga.

O agendamento de uma rotina de exclusão pode chamar o processamento de usuários vencidos. O backend continua sendo responsável por conferir status e prazo de 90 dias no banco antes de excluir os dados. O disparo do job não autoriza antecipar a exclusão. Frequência, retentativas e limites de entrega serão definidos ao implementar a integração com QStash.

## Criação de usuário pelo Google

O comportamento planejado para o primeiro login com Google é criar automaticamente um **usuário já `ACTIVE`**, aproveitando os dados disponíveis da conta, como e-mail e nome de exibição. Esse cadastro representa identidade de usuário; não cria um cliente bancário nem preenche dados de cliente.

1. O frontend autentica com Google por Firebase Authentication.
2. O backend recebe e valida o ID token do Firebase para o projeto esperado, incluindo assinatura, emissor, audiência e validade.
3. Com a identidade Google e o e-mail verificado confirmados, o backend associa a identidade externa ao UUID local e cria o usuário com os dados validados e status `ACTIVE`.
4. Logins seguintes reutilizam o vínculo. Um login não deve criar duplicatas nem reativar automaticamente usuários bloqueados, desativados ou com exclusão agendada. A vinculação com uma conta local já existente deve ter uma regra explícita.

O status ativo automático pertence ao cadastro por identidade Google validada. O fluxo atual de cadastro por e-mail continua criando `PENDING` e exigindo confirmação por código. Senhas locais continuam seguindo a política Argon2id definida; a integração Google não deve fabricar uma senha local.

Referências: [login Google com Firebase](https://firebase.google.com/docs/auth/web/google-signin) e [validação de ID tokens no backend](https://firebase.google.com/docs/auth/admin/verify-id-tokens).

## Critérios do free tier

Os valores abaixo são uma referência consultada na data deste documento, e não configurações ou cotas reservadas para o projeto.

| Provedor | Referência considerada |
| --- | --- |
| Cloud Run | Na modalidade por requisição, 2 milhões de requisições, 180 mil vCPU-segundos e 360 mil GiB-segundos por mês na franquia indicada. [Preços](https://cloud.google.com/run/pricing). |
| Supabase | Banco de 500 MB e até dois projetos ativos no plano Free; projetos gratuitos podem pausar após uma semana sem atividade. [Planos](https://supabase.com/pricing). |
| Cloudflare Pages | 500 builds por mês no plano Free; Functions têm cotas próprias de Workers. [Limites](https://developers.cloudflare.com/pages/platform/limits/). |
| Upstash Redis | 250 MB, 500 mil comandos mensais e 10 GB de banda mensal no plano Free consultado. [Preços](https://upstash.com/pricing/redis). |
| SendPulse SMTP | Até 12 mil e-mails mensais no plano gratuito informado para SMTP. [Preços](https://sendpulse.com/pricing/smtp). |
| New Relic | 100 GB mensais de ingestão e um usuário gratuito de plataforma completa na oferta consultada. [Preços](https://newrelic.com/pricing). |
| Pub/Sub | Primeiros 10 GiB mensais de throughput da modalidade Message Delivery Basic por conta de faturamento; armazenamento e transferência têm regras próprias. [Preços](https://cloud.google.com/pubsub/pricing). |
| Cloudflare Workflows | Incluído no Workers Free, com franquias próprias; referência de 3 mil steps por dia e invocações compartilhadas com Workers. [Preços](https://developers.cloudflare.com/workflows/reference/pricing/). |
| Upstash QStash | Mil mensagens por dia no plano Free consultado. [Preços](https://upstash.com/pricing/qstash). |
| Firebase Authentication | Login social entre as opções sem custo; habilitar Identity Platform altera as cotas e a modalidade aplicável. [Preços](https://firebase.google.com/pricing) e [planos](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans). |

Contas de faturamento e planos são configurados por serviço. A franquia de Cloud Run ou Pub/Sub não significa que esses produtos estejam disponíveis em um projeto Firebase limitado ao plano Spark. Ao combinar os serviços no mesmo projeto Google Cloud, a configuração de faturamento deve considerar o plano aplicável ao Firebase.

## Situação da implementação

Este documento registra decisões e comportamentos futuros. Não provisiona serviços, não adiciona credenciais e não ativa autenticação, cache, mensageria, sagas, agendamentos ou exportação de telemetria.

- A migração do banco para PostgreSQL/R2DBC foi integrada pelo [PR #23](https://github.com/jvondoellinger/SimuBank/pull/23). A conexão hospedada depende das variáveis do projeto Supabase.
- O código atual usa **SendPulse SMTP**, integrado pelo [PR #24](https://github.com/jvondoellinger/SimuBank/pull/24), preservando a porta compartilhada `EmailSender`. A entrega hospedada depende das credenciais e do remetente autorizado na conta do provedor.
- Logs SLF4J + Log4j2 e a preparação do agente New Relic foram integrados pelo [PR #25](https://github.com/jvondoellinger/SimuBank/pull/25), com encaminhamento de logs, métricas de logging e tracing habilitados na configuração. A ingestão hospedada depende da nova licença e de validação conectada; dashboards e alertas ainda serão configurados.
- A criação automática `ACTIVE` pelo Google ainda precisa de contratos, vínculo de identidade externa e implementação do fluxo Firebase.
- A classe `Intent` existe; persistência e aplicação da idempotência nas features continuam pendentes. Entregas repetidas de eventos, jobs ou etapas de saga precisarão ser tratadas ao implementar esses fluxos.

Credenciais de banco, SMTP e serviços, tokens e chaves privadas devem continuar fora do repositório e ser fornecidos ao backend por configuração segura de ambiente. Dados sensíveis não devem aparecer em logs ou telemetria. Portas e regras de negócio continuam no domínio; integrações concretas pertencem aos adapters e às configurações dos módulos.
