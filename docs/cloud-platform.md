# Provedores e arquitetura de nuvem

**Português (Brasil)** | [English (US)](en-us/cloud-platform.md)

Decisão inicial em **9 de dezembro de 2026**. Hospedagem e mensageria revisadas em **23 de dezembro de 2026**.

## Decisão e motivação

O SimuBank adotará os provedores abaixo para colocar o sistema bancário simulado em nuvem. A escolha foi feita considerando essas opções como as mais adequadas ao projeto entre as alternativas gratuitas avaliadas, com prioridade para os limites do free tier, serviços gerenciados, menor trabalho operacional e possibilidade de acompanhar o funcionamento do sistema.

A meta é operar gratuitamente dentro das cotas disponíveis, sem cadastrar cartão. Render e CloudAMQP foram selecionados para substituir Google Cloud Run e Google Cloud Pub/Sub, cujo uso regular no free tier exige uma conta de faturamento ativa no Google Cloud. Franquias, condições de uso, região, tráfego entre provedores e recursos adicionais precisam entrar no dimensionamento; gratuidade não representa capacidade ilimitada. As referências oficiais abaixo permitem revisar essa decisão quando o volume ou as ofertas mudarem.

## Responsabilidades dos provedores

| Responsabilidade | Provedor escolhido | Uso no SimuBank |
| --- | --- | --- |
| API em nuvem | **Render** | Executar a API Spring Boot/WebFlux em um Web Service gratuito baseado em Docker com Java 21. |
| Banco de dados em nuvem | **Supabase** | Hospedar PostgreSQL, com acesso do backend por R2DBC. |
| Frontend em nuvem | **Cloudflare Pages** | Hospedar e distribuir o frontend, que consumirá a API. |
| Cache em nuvem | **Upstash Redis** | Oferecer cache compartilhado entre instâncias da API. |
| E-mail transacional | **SendPulse** | Enviar confirmações e outras mensagens via API REST por HTTPS no deploy hospedado. |
| Observabilidade e monitoramento | **New Relic** | Receber e armazenar telemetria: logs, métricas e traces; disponibilizar consultas, dashboards e alertas. |
| Mensageria em nuvem | **CloudAMQP (RabbitMQ)** | Hospedar o broker AMQP para publicar e consumir eventos assíncronos por exchanges, filas e bindings. |
| Orquestração gerenciada de sagas | **Cloudflare Workflows** | Coordenar etapas duráveis, retentativas e ações de compensação de processos distribuídos. |
| Agendamento de jobs em nuvem | **Upstash QStash** | Disparar jobs e chamadas HTTP agendadas para rotinas do backend. |
| Autenticação com Google | **Firebase Authentication** | Autenticar com Google e fornecer a identidade validada para criar o usuário local. |

O Supabase fornece o banco PostgreSQL; a autenticação escolhida é Firebase. RabbitMQ transporta eventos, Workflows coordena processos e QStash dispara rotinas agendadas. As compensações de uma saga precisam ser definidas pelo negócio e implementadas nas operações participantes.

## Fluxo entre os serviços

```mermaid
flowchart LR
    Browser[Navegador] --> Pages[Cloudflare Pages]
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

O diagrama representa integrações planejadas. As instâncias da API devem manter o estado durável nos serviços externos; o encerramento ou a criação de uma instância não deve controlar o andamento de um job ou saga.

O job de exclusão foi definido para execução no Upstash QStash a cada hora (`0 * * * *`), chamando `POST /internal/users/deletions/process` com assinatura JWT e lote de até 500. A aplicação revalida status e prazo individual de 30 dias no banco. A configuração do agendamento e a rotação das chaves estão descritas em [Exclusão definitiva por webhook](users-features.md#exclusão-definitiva-por-webhook).

## Hospedagem e mensageria

O Render Free hospeda o backend como um container Docker ligado a `0.0.0.0` e à porta informada pela variável `PORT`. O deploy pelo GitHub deverá incluir o JAR da aplicação e, quando habilitado, o agente Java do New Relic. A JVM e o agente precisam ser dimensionados para os 512 MB da instância, com validação de consumo de memória, inicialização e carga.

O Web Service entra em suspensão após 15 minutos sem tráfego de entrada e pode levar aproximadamente um minuto para reiniciar. O armazenamento local é efêmero. O consumidor AMQP só processará mensagens enquanto a API estiver em execução, e uma publicação no broker não desperta o Web Service. Para processamento em períodos de inatividade, poderá ser avaliado um disparo HTTP agendado pelo QStash para despertar a API e processar mensagens pendentes dentro das cotas gratuitas. O processamento contínuo não é garantido nesse plano. Referências [Render Docker](https://render.com/hosting/docker) e [limites do Render Free](https://render.com/docs/free).

A integração planejada com RabbitMQ usará Spring AMQP (`AMQPS`), credenciais e virtual host fornecidos pelo CloudAMQP, conexões reutilizadas e exchanges, filas e bindings definidos de acordo com os eventos do domínio. Mensagens deverão ser persistentes quando necessário, com confirmação do publicador, acknowledgment pelo consumidor após a conclusão durável do processamento, retentativas limitadas e Dead Letter Queues. Redelivery exige consumidores idempotentes. O trabalho entre PostgreSQL e o broker deve considerar o padrão Transactional Outbox para publicação confiável. O código e as políticas específicas serão definidos na implementação de mensageria.

As portas SMTP 25, 465 e 587 são bloqueadas nos Web Services gratuitos do Render. O adapter SendPulse atual utiliza SMTP e precisa de uma implementação HTTP baseada na API REST do mesmo provedor antes da implantação do fluxo de e-mail. A porta compartilhada `EmailSender` permanece como contrato. Referências [restrições de SMTP no Render](https://render.com/docs/outbound-connections#blocked-ports) e [API transacional do SendPulse](https://sendpulse.com/integrations/api/smtp).

Para administrar os serviços pelo Codex, usar o [MCP oficial do Render](https://render.com/docs/mcp-server), com OAuth, e a [CLI oficial do CloudAMQP](https://github.com/cloudamqp/cli), com a Customer API key. A [CLI rabbitmqadmin](https://www.rabbitmq.com/docs/management-cli) pode administrar filas, exchanges e bindings pela API HTTPS do broker com suas próprias credenciais. As chaves ficam fora do repositório.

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
| Render | 750 horas de instância gratuitas por workspace/mês, 512 MB de RAM, suspensão após 15 minutos de inatividade e URL HTTPS. Cartão dispensado no plano Free. [Limites](https://render.com/docs/free) e [preços](https://render.com/pricing). |
| Supabase | Banco de 500 MB e até dois projetos ativos no plano Free; projetos gratuitos podem pausar após uma semana sem atividade. [Planos](https://supabase.com/pricing). |
| Cloudflare Pages | 500 builds por mês no plano Free; Functions têm cotas próprias de Workers. [Limites](https://developers.cloudflare.com/pages/platform/limits/). |
| Upstash Redis | 250 MB, 500 mil comandos mensais e 10 GB de banda mensal no plano Free consultado. [Preços](https://upstash.com/pricing/redis). |
| SendPulse SMTP | Até 12 mil e-mails mensais no plano gratuito informado para SMTP. [Preços](https://sendpulse.com/pricing/smtp). |
| New Relic | 100 GB mensais de ingestão e um usuário gratuito de plataforma completa na oferta consultada. [Preços](https://newrelic.com/pricing). |
| CloudAMQP RabbitMQ | Little Lemur gratuito sem cartão, 1 milhão de mensagens mensais, até 100 filas, 20 conexões e 10 mil mensagens enfileiradas. Instâncias sem publicação/consumo por dois meses podem ser excluídas. [Planos](https://www.cloudamqp.com/plans/). |
| Cloudflare Workflows | Incluído no Workers Free, com franquias próprias; referência de 3 mil steps por dia e invocações compartilhadas com Workers. [Preços](https://developers.cloudflare.com/workflows/reference/pricing/). |
| Upstash QStash | Mil mensagens por dia no plano Free consultado. [Preços](https://upstash.com/pricing/qstash). |
| Firebase Authentication | Login social entre as opções sem custo; habilitar Identity Platform altera as cotas e a modalidade aplicável. [Preços](https://firebase.google.com/pricing) e [planos](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans). |

Os planos gratuitos serão usados sem adicionar meios de pagamento. Para login social, Firebase Authentication pode operar no plano Spark conforme a modalidade de autenticação e as cotas aplicáveis.

## Situação da implementação

Este documento registra a arquitetura e a situação das integrações. O job de exclusão exige configurar o agendamento externo e a URL pública implantada.

- A migração do banco para PostgreSQL/R2DBC foi integrada pelo [PR #23](https://github.com/jvondoellinger/SimuBank/pull/23). A conexão hospedada depende das variáveis do projeto Supabase.
- O código atual usa **SendPulse SMTP**, integrado pelo [PR #24](https://github.com/jvondoellinger/SimuBank/pull/24), preservando a porta compartilhada `EmailSender`. A adaptação para a API REST do SendPulse e a validação da entrega no Render ainda estão pendentes.
- Logs SLF4J + Log4j2 e a preparação do agente New Relic foram integrados pelo [PR #25](https://github.com/jvondoellinger/SimuBank/pull/25), com encaminhamento de logs, métricas de logging e tracing habilitados na configuração. A ingestão hospedada depende da nova licença e de validação conectada; dashboards e alertas ainda serão configurados.
- A rota de processamento de exclusões valida assinaturas QStash e o prazo de 30 dias. O script de configuração do job prepara o agendamento horário, que depende da URL pública no Render e das credenciais da região do QStash.
- O empacotamento Docker, a implantação no Render e a integração do RabbitMQ/CloudAMQP ainda precisam ser implementados e validados.
- A criação automática `ACTIVE` pelo Google ainda precisa de contratos, vínculo de identidade externa e implementação do fluxo Firebase.
- A classe `Intent` existe; persistência e aplicação da idempotência nas features continuam pendentes. Entregas repetidas de eventos, jobs ou etapas de saga precisarão ser tratadas ao implementar esses fluxos.

Credenciais de banco, SMTP e serviços, tokens e chaves privadas devem continuar fora do repositório e ser fornecidos ao backend por configuração segura de ambiente. Dados sensíveis não devem aparecer em logs ou telemetria. Portas e regras de negócio continuam no domínio; integrações concretas pertencem aos adapters e às configurações dos módulos.
