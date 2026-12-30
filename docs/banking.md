# Domínio bancário simulado

**Português (Brasil)** | [English (US)](en-us/banking.md)

## Identidade e privacidade

A conta de acesso pertence a Users. Clients representa uma pessoa física maior de idade, com CPF único e imutável, nome completo, data de nascimento e endereço brasileiro. Há um cliente por usuário. ViaCEP valida CEP e componentes postais disponibilizados pelo serviço. Número e complemento são declarados pelo cliente. CPF, nome, e-mail e endereço devem permanecer fora dos logs, eventos de integração e metadados Stripe. Eventos usam identificadores mínimos vinculados ao titular e, quando necessário para o extrato, a descrição fornecida pelo usuário. O payload fica temporariamente na outbox e é eliminado após a entrega ou na limpeza definitiva.

A alteração cadastral exige um código enviado ao e-mail verificado. Cada desafio é vinculado à solicitação exata e sua versão, expira e limita tentativas. A confirmação exige sessão autenticada.

## Exclusão e retenção

Os arts. 6, 15, 16 e 18 da [LGPD](https://planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709compilado.htm) orientam a minimização, o encerramento do tratamento e as hipóteses específicas de conservação. O art. 12 distingue dados anonimizados de dados que ainda permitem reidentificação. Os 30 dias são a janela de cancelamento definida pelo SimuBank.

A [Circular BCB 3.978/2020](https://normativos.bcb.gov.br/Lists/Normativos/Attachments/50905/Circ_3978_v5_L.pdf), arts. 1 e 67, estabelece retenção mínima de dez anos para determinados registros de instituições autorizadas a funcionar pelo Banco Central. O escopo atual é um simulador de saldo virtual e pagamentos em ambiente de teste. A aplicação de obrigações setoriais deve ser reavaliada se o modelo operacional mudar.

O art. 15 do [Marco Civil da Internet](https://planalto.gov.br/ccivil_03/_ato2011-2014/2014/lei/l12965.htm) prevê guarda de registros de acesso a aplicações por seis meses para provedores que sejam pessoas jurídicas e exerçam a atividade organizada, profissional e com fins econômicos. Essa avaliação depende do modelo de operação do SimuBank, inclusive eventual colaboração real. Registros de acesso sujeitos à guarda obrigatória devem ter finalidade, controle de acesso e prazo próprios.

Após a exclusão definitiva, o fluxo bancário prevê:

- Revogar sessões e apagar cadastro, CPF, endereço sem outros titulares e desafios de confirmação.
- Encerrar a conta virtual, cancelar agendamentos e impedir novas operações.
- Resolver operações pendentes de maneira idempotente e remover identificadores, descrições pessoais e vínculos que permitam reidentificação do histórico. Quando a anonimização efetiva não puder ser demonstrada, eliminar os dados sem base legal de conservação.
- Conservar somente os registros exigidos por obrigação legal ou os efetivamente anonimizados para fins legítimos. Definir prazo e acesso restrito para registros com base legal específica.
- Aplicar o prazo a cópias, filas e backups conforme sua política de expiração. Evitar o reprocessamento de dados excluídos durante restauração.
- Mapear o tratamento da Stripe e de outros fornecedores. Dados reais de colaboração com o desenvolvedor seguem finalidade e política próprias.

As regras são requisitos técnicos de privacidade. A avaliação jurídica e operacional deve considerar os tratamentos efetivamente realizados, incluindo logs, backups, fornecedores e eventuais obrigações de guarda aplicáveis.

## Pagamentos, contas e extratos

- Accounts é responsável pelo saldo virtual em BRL, lançamentos, reservas, transferências internas e agendamentos. Valores monetários usam unidades mínimas inteiras.
- Payments integra a Stripe em sandbox e define uma Strategy por modalidade. A disponibilidade depende da conta, país e moeda. A chave aceita tem prefixo de teste e eventos devem indicar ambiente de teste.
- A roleta de cartões opera sobre tentativas válidas por conta. Cada par contém um resultado esperado de aprovação e um de recusa, cuja ordem é sorteada. O resultado efetivo do provedor prevalece. A roleta usa identificadores oficiais de teste e dispensa dados reais de cartão.
- Statements projeta eventos de pagamentos e lançamentos, incluindo situação, horário, modalidade, valor e estornos. Eventos devem ser idempotentes e versionados.
- Webhooks Stripe exigem assinatura do corpo original, janela temporal, rotação de chaves e validação de origem na camada de Authentication. Logs estruturados registram identificadores e transições sem dados sensíveis.
- A colaboração real com o desenvolvedor é uma rota independente, inicialmente desabilitada, que retorna um Stripe Payment Link configurado.

## Como adicionar uma modalidade de pagamento

O worker cria uma intenção imutável (`PaymentIntent`) com o UUID do pagamento, a modalidade, o valor monetário e, somente para cartões simulados, o resultado esperado já persistido. O cadastro do cliente e o estado de liquidação ficam fora da intenção. A roleta é decidida antes do envio. Uma nova tentativa reutiliza o resultado e a chave de idempotência.

1. Declare a modalidade em `Payment.Method` e crie uma classe própria que implemente `PaymentStrategy` em `adapters.stripe`. Registre-a como componente Spring. `PaymentStrategies` exige exatamente uma implementação por modalidade na inicialização.
2. Implemente `method()`, `enabled()` e `start(PaymentIntent)`. A disponibilidade combina a configuração do método com a presença da chave de teste. O worker encaminha cada intenção pela modalidade. Desabilitar um método impede novas solicitações e preserva as retentativas das já aceitas.
3. Defina na estratégia os parâmetros exclusivos da modalidade. `StripeCheckout` monta sessões com as exclusões selecionadas pela estratégia. `StripeCard` confirma o cartão de teste selecionado. Para outro protocolo, crie um colaborador específico. `StripeSandboxGateway` cuida do transporte, da autenticação, do timeout e da idempotência. `StripePaymentProvider` consulta a modalidade efetiva, estorna e fecha operações inacabadas.
4. Cubra a disponibilidade, o formulário enviado e o resultado em `PaymentStrategiesTest` usando transporte simulado. Mantenha o registro no extrato, as reservas e a liquidação no fluxo de pagamentos existente.

## Integração entre módulos

Os módulos de negócio dependem exclusivamente de Shared. Eventos registrados na transação de origem são entregues pelo mecanismo de eventos Spring por meio de uma outbox R2DBC. Consumidores devem tolerar entrega repetida e fora de ordem. A aplicação define propriedades de duração, tentativas, intervalos, limites e credenciais por ambiente.

## Referências técnicas

- [Stripe Sandbox e cartões de teste](https://docs.stripe.com/testing)
- [Compatibilidade de métodos de pagamento](https://docs.stripe.com/payments/payment-methods/payment-method-support)
- [Webhooks Stripe](https://docs.stripe.com/webhooks)
- [ViaCEP](https://viacep.com.br/)
- [Spring Modulith Events](https://docs.spring.io/spring-modulith/reference/events.html)

## API e configurações

Todos os valores de entrada e saída monetários usam centavos de BRL. As operações de escrita autenticadas exigem o cookie de sessão e a origem permitida configurada em Authentication.

| Operação | Rota |
| --- | --- |
| Cadastrar cliente | `POST /api/clients` |
| Consultar cliente | `GET /api/clients/me` |
| Solicitar alteração | `POST /api/clients/me/changes` |
| Confirmar alteração | `POST /api/clients/me/changes/{id}/confirm` |
| Consultar saldo | `GET /api/accounts/me` |
| Transferir internamente | `POST /api/accounts/me/transfers` |
| Criar pagamento ou depósito | `POST /api/payments` |
| Consultar métodos disponíveis | `GET /api/payments/methods` |
| Consultar pagamento | `GET /api/payments/{id}` |
| Solicitar estorno integral | `POST /api/payments/{id}/refund` |
| Consultar extrato | `GET /api/statements?page=0&size=20` |
| Consultar transições do extrato | `GET /api/statements/{reference}/history` |
| Agendar operação | `POST /api/accounts/me/scheduled-payments` |
| Consultar agendamentos | `GET /api/accounts/me/scheduled-payments` |
| Consultar agendamento específico | `GET /api/accounts/me/scheduled-payments/{id}` |
| Cancelar agendamento pendente | `DELETE /api/accounts/me/scheduled-payments/{id}` |
| Obter link de colaboração | `GET /api/support/developer` |
| Receber eventos Stripe | `POST /internal/payments/stripe/webhook` |

Para Pix entre usuários e transferências internas imediatas ou agendadas, informe o destinatário como em `"recipient": {"type":"EMAIL","value":"pessoa@example.com"}`. Use `CPF` para o CPF cadastrado, `EMAIL` para o e-mail verificado ou `PHONE` para o telefone retornado em `phone` por `GET /api/accounts/me`. Cada conta recebe um número único com DDD 00, sem SMS. O servidor resolve a conta ativa antes de gravar a operação. O agendamento mantém o destino mesmo se o e-mail mudar. Clientes antigos podem enviar `destinationAccount` (UUID da conta) no lugar de `recipient`. Informar ambos é inválido.

Cada chave estende `RecipientKey<T>`. O resolver usa `instanceof` para selecionar a consulta e rejeita tipos desconhecidos, valores inválidos, envios para a própria conta e destinatários inativos. Para `RANDOM`, use o UUID exclusivo retornado em `randomKey` por `GET /api/accounts/me`. A chave é independente do ID da conta. Todos os tipos de chave usam o mesmo fluxo Pix.

O identificador de idempotência é um UUID enviado na operação de criar pagamento, transferir ou agendar. O mesmo identificador com dados diferentes gera conflito. Transferências internas são lançadas automaticamente na data programada. Pagamentos agendados via Stripe são iniciados quando vencem. Pix e outros meios que exigem ação retornam uma URL de Checkout e aguardam a confirmação do provedor.

O sandbox brasileiro consultado oferece crédito, débito, Pix e Apple Pay. `DYNAMIC_CHECKOUT` permite descobrir modalidades adicionais não cartão, elegíveis para BRL e habilitadas pelo Stripe. A roleta se aplica às estratégias `CARD`, `CREDIT_CARD` e `DEBIT_CARD`, compartilhando o mesmo par por conta. Carteiras digitais usam Checkout de teste e dependem da seleção e elegibilidade do dispositivo. Boleto e Google Pay estão implementados como estratégias configuráveis e permanecem desabilitados até a habilitação no Dashboard. A disponibilidade de carteiras digitais depende também do navegador. A API registra a modalidade efetiva confirmada pelo Stripe. Outros métodos de pagamento precisam ser elegíveis para BRL e habilitados na conta, conforme a integração e o país. A Stripe não oferece estorno de boleto pela mesma API de estornos usada para cartão e Pix. O botão de colaboração real usa um Payment Link separado.

Configurações principais em `application.properties`:

- `banking.clients.*` — URL e timeout ViaCEP, duração da validação postal, validade, janela, limites e segredo de confirmação de cadastro.
- `banking.events.*` — processamento de outbox, tentativas, intervalos, tamanho do lote e lease.
- `banking.payments.stripe.*` — `STRIPE_SANDBOX_API_KEY`, versão da API, timeout e URLs de retorno do Checkout.
- `banking.payments.methods.*` — métodos de pagamento habilitados.
- `banking.payments.roulette.*` — identificadores de teste de aprovação e recusa.
- `banking.payments.worker.*` — execução, timeout, lease, lote, tentativas e janela máxima de reenvio de pagamentos. O padrão de 20 horas fica abaixo da retenção de chaves de idempotência da [Stripe API v1](https://docs.stripe.com/api/idempotent_requests). Operações fora da janela passam para `REVIEW_REQUIRED` para conciliação.
- `spring.task.scheduling.pool.size` — número de threads independentes para os workers duráveis.
- `banking.schedules.*` — horizonte máximo e frequência de execução de agendamentos.
- `banking.support.*` — `DEVELOPER_SUPPORT_ENABLED` e `DEVELOPER_SUPPORT_PAYMENT_LINK`.
- `authentication.stripe-webhook.*` — `STRIPE_WEBHOOK_CURRENT_KEY`, `STRIPE_WEBHOOK_NEXT_KEY`, `STRIPE_WEBHOOK_ALLOWED_IPS`, tolerância temporal e limite de tamanho do corpo.

## Pix entre usuários no sandbox

O Pix entre usuários usa um [PaymentIntent da Stripe](https://docs.stripe.com/payments/pix/accept-a-payment?payment-ui=direct-api) em BRL e dados de cobrança fictícios. Requer chave de teste, Pix habilitado e o webhook assinado descrito abaixo. A transferência interna continua usando o saldo do remetente em `POST /api/accounts/me/transfers`.

1. Envie `POST /api/payments/pix` com `idempotencyKey` (UUID), `amount` (centavos), `description` opcional e `recipient` para envio direto. Omita os dois campos de destino para gerar uma cobrança própria. Reutilize a chave apenas para repetir a mesma operação.
2. A resposta `202` identifica o pagamento. Consulte `GET /api/payments/{id}` até `REQUIRES_ACTION`. Compartilhe `qrCodeUrl` (PNG) ou `copyPaste` até `expiresAt`. Use `actionUrl` para simular o pagamento na Stripe. Apenas os participantes autenticados podem consultar ou cancelar com `DELETE /api/payments/pix/{id}` enquanto a cobrança estiver em `PENDING` ou `REQUIRES_ACTION`.
3. Após `payment_intent.succeeded` validado, o beneficiário recebe o crédito mesmo offline. Consulte `GET /api/statements` e `GET /api/statements/{reference}/history`. O evento `PaymentStatusChanged` informa o depósito e, em envios identificados, registra `EXTERNAL_OUT` para o iniciador sem debitar seu saldo. Quem paga um código compartilhado fora da aplicação não é identificado como usuário.
4. O backend confere a validade ao liquidar e encerra cobranças vencidas periodicamente (`banking.payments.pix.expiry-interval`, padrão de 30 s). Cancelamento e confirmação disputam o mesmo bloqueio. Uma confirmação tardia após falha, cancelamento ou expiração não gera crédito. Confira divergências no sandbox antes de qualquer conciliação manual.

## Configuração do webhook Stripe

Após disponibilizar o endereço HTTPS da API, criar um endpoint de sandbox no Stripe Workbench com o caminho `/internal/payments/stripe/webhook`. Selecionar os eventos `payment_intent.succeeded`, `payment_intent.payment_failed`, `payment_intent.processing`, `payment_intent.requires_action`, `payment_intent.canceled`, `checkout.session.completed`, `checkout.session.async_payment_succeeded`, `checkout.session.async_payment_failed`, `checkout.session.expired`, `charge.refunded`, `charge.dispute.created`, `charge.dispute.closed` e `refund.failed`. Salvar o segredo de assinatura em `STRIPE_WEBHOOK_CURRENT_KEY`, usando o armazenamento de segredos do ambiente de execução. A API aceita a chave próxima durante a rotação. Configurar proxies confiáveis e cabeçalho de origem de acordo com a topologia real do Render e validar a [lista oficial de IPs](https://stripe.com/files/ips/ips_webhooks.json). Executar testes de assinatura, replay idempotente e uma operação assíncrona completa após o deploy.

A chave de colaboração real não é utilizada nos pagamentos simulados. A Stripe sandbox exige somente a chave com as permissões necessárias. O link de colaboração é uma URL HTTPS `buy.stripe.com` de modo real, ativada explicitamente.

## Execução dos jobs agendados

O QStash chama `POST /internal/accounts/scheduled-payments/process` a cada dois minutos e `POST /internal/users/deletions/process` a cada hora. Ambos exigem `Upstash-Signature`, com chaves atual e próxima e URL exata configuradas. São 744 disparos diários antes de retentativas, dentro da cota gratuita consultada.

Os prazos futuros permanecem no PostgreSQL. Quando o webhook é recebido, o worker publica apenas os UUIDs elegíveis nas filas duráveis `simubank.jobs.scheduled-payment.v1` e `simubank.jobs.user-deletion.v1`, confirma as publicações e processa cada mensagem. O acknowledgment ocorre após a conclusão transacional. A seleção e a confirmação de elegibilidade permitem reentregas seguras e respeitam cancelamentos. Mensagens inválidas seguem para `.dead` e falhas transitórias são reenfileiradas. O lote e o prazo do worker são configuráveis e a fila continua disponível para o próximo disparo ou retentativa.

Configure `CLOUDAMQP_URL` com a URL AMQPS do broker ou use o RabbitMQ local do Compose. Depois de publicar a API, configure `QSTASH_TOKEN`, `QSTASH_CURRENT_SIGNING_KEY`, `QSTASH_NEXT_SIGNING_KEY`, `QSTASH_DELETION_WEBHOOK_URL` e `QSTASH_SCHEDULED_PAYMENTS_WEBHOOK_URL`. Execute `scripts/configure-deletion-job.ps1` e `scripts/configure-scheduled-payment-job.ps1`. `QSTASH_SCHEDULED_PAYMENTS_CRON` permite alterar a frequência. Os workers usam threads virtuais sob demanda e operações reativas de banco e pagamento.
