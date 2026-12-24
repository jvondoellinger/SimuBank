# Logs e APM com New Relic

**Português (Brasil)** | [English (US)](en-us/newrelic.md)

## Configuração

O profile Maven `newrelic`, no módulo `application`, baixa o agente Java oficial na versão fixa `9.6.0`. Ele extrai apenas `newrelic.jar` e copia a configuração sanitizada de `application/newrelic/newrelic.yml` para `application/target/newrelic/`.

O agente fica fora de `BOOT-INF/lib` e precisa ser carregado com `-javaagent`. Apenas adicionar uma dependência Maven não instrumenta a JVM. O build comum continua disponível sem o agente. Preparar os arquivos não ativa exportação nos testes normais.

SLF4J + Log4j2 continuam sendo utilizados. A configuração habilita encaminhamento de logs, métricas de logging e tracing distribuído. APM e métricas JVM dependem da instrumentação suportada; dashboards, alertas e monitoramento da infraestrutura do Render ainda exigem configuração própria.

## Variáveis de ambiente

| Variável | Uso |
| --- | --- |
| `NEW_RELIC_LICENSE_KEY` | Nova license key de ingestão; obrigatória ao iniciar com o agente, sem valor padrão. |
| `NEW_RELIC_APP_NAME` | Nome no APM; referência `SimuBank`, também definida no YAML. |
| `NEW_RELIC_APPLICATION_LOGGING_ENABLED` | Integração de logging; referência `true`. |
| `NEW_RELIC_APPLICATION_LOGGING_FORWARDING_ENABLED` | Encaminhamento de logs; referência `true`. |
| `NEW_RELIC_APPLICATION_LOGGING_FORWARDING_MAX_SAMPLES_STORED` | Limite de amostras por minuto; referência `1000`. Acima dele pode haver amostragem. |

A user key é usada para administrar ou consultar APIs do New Relic e não é necessária na aplicação. A licença deve chegar ao processo pelo ambiente, pela configuração de execução da IDE ou pelo armazenamento de segredos da implantação. Não a coloque no YAML, POM, argumentos JVM ou arquivos versionados. As chaves compartilhadas no chat não foram incorporadas.

O agente lê essas variáveis diretamente, fora do Spring. `.env.example` contém placeholders; os scripts não carregam `.env` automaticamente. Os scripts verificam a presença da licença sem mostrar seu valor.

## Build e inicialização

Na raiz, com Java 21 e as demais variáveis de banco, SMTP, pepper e verificação configuradas:

```powershell
.\mvnw.cmd -Pnewrelic -pl application -am package -DskipTests
.\scripts\run.ps1 -NewRelic
```

Linux/macOS:

```sh
./mvnw -Pnewrelic -pl application -am package -DskipTests
./scripts/run.sh --newrelic
```

Sem `-NewRelic` ou `--newrelic`, o script inicia a aplicação sem anexar o agente. Argumentos posteriores são repassados à aplicação.

No IntelliJ, adicione caminhos absolutos nas VM options:

```text
-javaagent:<diretório>/application/target/newrelic/newrelic.jar
-Dnewrelic.config.file=<diretório>/application/target/newrelic/newrelic.yml
```

Configure a licença no ambiente dessa execução. Não a passe como argumento.

## Dados sensíveis e ingestão

Os logs próprios do agente vão para stdout. Auditoria, captura de parâmetros, envio de contexto MDC/ThreadContext e decoração local ficam desabilitados. Headers de requisição e resposta e parâmetros de mensagens são excluídos dos atributos. SQL permanece ofuscado e explain plans estão desabilitados. Auto-instrumentação de browser fica desabilitada nesta API.

Essas opções complementam a sanitização existente: logs da aplicação devem continuar omitindo credenciais, senhas, códigos, links de confirmação, e-mails e dados bancários. Configurações da conta podem sobrepor as definições locais e precisam respeitar essa política.

O limite de amostras não garante coleta de todos os logs nem estabelece um teto de custo da conta. Use um único caminho de encaminhamento ao New Relic; outro coletor exportando as mesmas linhas causaria duplicação.

## Confirmar a chegada dos dados

1. Configure a nova licença e inicie com o agente.
2. Confira no stdout a inicialização e o registro da aplicação, sem habilitar auditoria.
3. Consulte um usuário existente ou use outra operação de leitura que produza um log de adapter.
4. Em **APM & services**, procure `SimuBank`. Em **Logs**, filtre por `entity.name = 'SimuBank'`.
5. Consulte `SELECT count(*) FROM Log WHERE entity.name = 'SimuBank' SINCE 15 minutes ago` no NRQL.

Se não houver dados, confira licença/ambiente, região da conta, saída HTTPS, carregamento efetivo do agente e configurações de encaminhamento da conta. Não crie nem exclua dados apenas para testar logging.

## Rastrear requisições e gargalos

A resposta da API inclui `X-Request-Id`. Use esse valor para encontrar a linha `HTTP` e os logs de operação correspondentes. As linhas registram a rota parametrizada, o status e `durationMs`. Os logs dos timers registram o módulo ou integração, o nome fixo da operação, o resultado e o tipo de erro quando houver falha. As dimensões das métricas ficam limitadas a nomes de operações e resultados.

Um administrador autenticado pode consultar `/actuator/metrics` com seu cookie de acesso. Use `/actuator/metrics/http.server.requests` para a latência HTTP e `/actuator/metrics/simubank.operation.duration?tag=component:stripe` para as operações da Stripe. A lista mostra também as métricas de JVM e das integrações instrumentadas pelo Spring. `/actuator/health` expõe apenas o estado agregado.

Com o agente ativo, os timers de operação aparecem no New Relic como `Custom/SimuBank/<componente>/<operação>/<resultado>`. Em **APM & services**, use as transações para localizar rotas lentas. Em **Logs**, procure pelo valor do ID para rastrear uma requisição. O nome da aplicação identifica o ambiente local ou hospedado.

## Validação e limites

`.\mvnw.cmd -Pnewrelic clean verify` executa a suíte e os testes `NewRelicPackagingIT`: empacotamento separado, configuração sem credenciais e carregamento real no Java 21 com o agente explicitamente desabilitado. Esse subprocesso remove variáveis New Relic e opções Java herdadas. Os testes não usam as chaves do ambiente nem enviam telemetria.

Essa validação offline não comprova ingestão na conta. A confirmação em APM/Logs depende da nova licença e da execução conectada.

No Render, o container deverá incluir o JAR da aplicação, `newrelic.jar`, YAML e argumentos de inicialização. Saída HTTPS, consumo de RAM do agente nos 512 MB disponíveis, suspensão por inatividade e encerramento do processo precisam ser considerados no deploy. A implantação e a integração da infraestrutura do Render ainda estão pendentes.

Referências: [agente 9.6.0](https://docs.newrelic.com/docs/release-notes/agent-release-notes/java-release-notes/java-agent-960/), [instalação](https://docs.newrelic.com/docs/apm/agents/java-agent/installation/java-agent-installation-app-servers/), [logs em contexto](https://docs.newrelic.com/docs/logs/logs-context/java-configure-logs-context-all/), [configuração](https://docs.newrelic.com/docs/apm/agents/java-agent/configuration/java-agent-configuration-config-file/) e [tipos de chave](https://docs.newrelic.com/docs/apis/intro-apis/new-relic-api-keys/).
