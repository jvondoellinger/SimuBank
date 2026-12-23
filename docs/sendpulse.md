# E-mail transacional com SendPulse SMTP

**Português (Brasil)** | [English (US)](en-us/sendpulse.md)

## Contrato e implementação

`shared.email.EmailSender.send(EmailMessage)` continua retornando `Mono<Void>`. O adapter é `shared.adapters.email.sendpulse.SendPulseEmailSender`; ele substitui a implementação HTTP do SimpleMail. Outros módulos continuam consumindo a mesma porta e compondo mensagens independentes do provedor.

O construtor recebe `SendPulseProperties`, `JavaMailSender` e o scheduler SMTP. `SendPulseConfiguration` cria o sender e o scheduler a partir do objeto de configuração tipado. Cada envio monta uma mensagem MIME UTF-8 com alternativas texto e HTML; o conteúdo HTML e os atributos são escapados. Assunto, corpo, URL da aplicação e ação vêm de `EmailMessage`. Mensagens sem links continuam suportadas.

A implementação utiliza Spring Mail/Jakarta Mail. SMTP é bloqueante: criação e envio da mensagem são adiados até a assinatura e executados em `boundedElastic` dedicado, sem bloquear as threads WebFlux. Não há `block()` nem `subscribe()` manual no código de produção.

## Implantação planejada no Render

O adapter atual usa SMTP, conforme descrito neste documento. O plano gratuito do Render bloqueia as portas 25, 465 e 587. Antes de implantar o cadastro por e-mail no Render, será necessário implementar o envio pela [API REST do SendPulse](https://sendpulse.com/integrations/api/smtp) por HTTPS, preservando o contrato `EmailSender` e a sanitização de falhas e logs. Veja a [arquitetura de nuvem](cloud-platform.md) e as [restrições do Render](https://render.com/docs/outbound-connections#blocked-ports).

## Configuração por ambiente

| Variável | Comportamento |
| --- | --- |
| `SENDPULSE_SMTP_HOST` | Padrão público `smtp-pulse.com`; confirme os dados no painel do provedor. |
| `SENDPULSE_SMTP_PORT` | Padrão `587`. |
| `SENDPULSE_SMTP_USERNAME` | Login SMTP obrigatório; sem valor padrão. |
| `SENDPULSE_SMTP_PASSWORD` | Senha SMTP obrigatória; sem valor padrão. |
| `SENDPULSE_SENDER_EMAIL` | Remetente obrigatório e autorizado no SendPulse; sem valor padrão. |
| `SENDPULSE_SMTP_SECURITY` | `STARTTLS` por padrão; `TLS` usa TLS implícito, normalmente na porta 465. |
| `SENDPULSE_SOCKET_TIMEOUT` | Timeout de conexão, leitura e escrita; padrão `5s`, em milissegundos positivos compatíveis com o cliente SMTP. |
| `SENDPULSE_DELIVERY_TIMEOUT` | Limite do publisher de envio, incluindo espera na fila; padrão `15s`. |
| `SENDPULSE_MAX_CONCURRENCY` | Máximo de workers SMTP; padrão `2`. |
| `SENDPULSE_QUEUE_CAPACITY` | Limite da fila por worker; padrão `64`. |

As propriedades ficam sob `shared.email.sendpulse`. Credenciais e remetente são obrigatórios na inicialização, validados sem expor valores nas mensagens de erro. `SendPulseProperties.toString()` retorna somente uma indicação de conteúdo oculto. Não use as antigas variáveis `SIMPLEMAIL_*`; elas não configuram o novo adapter. O arquivo `.env.example` contém apenas placeholders. O processo Java recebe os valores por ambiente ou configuração da IDE; não carrega `.env` automaticamente.

Copie host, porta, login e senha da seção SMTP da sua conta. O remetente precisa estar autorizado. Autenticação de domínio e limites do plano devem ser conferidos no painel. Referências: [configuração SMTP SendPulse](https://sendpulse.com/knowledge-base/smtp/smtp-sendpulse-phpmailer), [configurar remetente](https://sendpulse.com/knowledge-base/smtp/setup-smtp-server) e [limites SMTP](https://sendpulse.com/knowledge-base/smtp/limits).

## TLS, logs e falhas

`STARTTLS` exige a negociação TLS; o envio falha se ela não puder ocorrer. `TLS` estabelece a conexão já criptografada. Ambos verificam a identidade do servidor e usam a confiança padrão da JVM, sem certificados aceitos indiscriminadamente. A opção `NONE` existe somente para servidores de teste em loopback; configuração sem TLS para host remoto é rejeitada.

SMTP AUTH permanece habilitado. Debug de sessão e autenticação fica desligado. Não são registrados login, senha, remetente, destinatário, código, link ou conteúdo. Logs SLF4J + Log4j2 informam início, aceitação, falha e cancelamento por ID de operação; erros e causas brutas do SMTP não são propagados na `EmailDeliveryException`.

A conclusão indica aceitação pelo servidor SMTP, sem confirmar chegada à caixa de entrada. Falhas de autenticação, TLS, conexão, timeout ou envio usam `EmailDeliveryException`, convertida pelas features em `503` sanitizado. Não há repetição automática. Cancelamento ou timeout não garantem desfazer um envio que o servidor já aceitou; por isso o adapter não repete a mensagem silenciosamente.

## Verificação e limites

Execute `.\mvnw.cmd clean verify` com Java 21 e Docker. GreenMail fornece SMTP autenticado isolado em loopback; Testcontainers fornece PostgreSQL. Testes cobrem MIME UTF-8, texto/HTML, escape de conteúdo, link de confirmação, envio genérico, falha de autenticação/TLS, logs sanitizados, execução fora do event loop, cancelamento em fila, timeout e configuração segura. O fluxo HTTP de confirmação continua validando o código recebido por SMTP local.

Os testes não acessam SendPulse nem enviam e-mail real. Uma conta ativada, credenciais SMTP e remetente autorizado são necessários para validar a entrega hospedada. O cadastro por e-mail continua `PENDING` até confirmar o código; o fluxo futuro de login Google permanece uma integração separada.
