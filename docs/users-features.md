# Features de usuários e confirmação de e-mail

**Português (Brasil)** | [English (US)](en-us/users-features.md)

## Organização

Cada caso de uso fica em `apis/users/.../application/features/<feature>/`, com endpoint, request/response próprios, mapper, comando ou query e seu handler. `UserCommandDispatcher` e `UserQueryDispatcher` encaminham o contrato compartilhado ao handler registrado. Todos os handlers retornam `Mono<T>`; a listagem retorna `Mono<Pagination<User>>` e o mapper produz o DTO HTTP.

O domínio contém as regras de ciclo de vida e de verificação. Features usam portas; adapters de persistência, SMTP SendPulse e geração de códigos implementam essas portas. A pasta `adapters.persistence.r2dbc` contém apenas os detalhes R2DBC usados pelos adapters em `adapters.persistence`. As chamadas R2DBC são reativas e não utilizam scheduler de persistência. O SMTP usa Spring Mail em scheduler limitado próprio, com timeouts configuráveis.

O [módulo de autenticação](authentication.md) protege as rotas com Spring Security. Users realiza cadastro, confirmação e recuperação, e verifica a propriedade do recurso a partir da identidade `CurrentActor` do shared.

## Rotas

| Método e rota | Entrada | Resultado |
| --- | --- | --- |
| `POST /api/users/register` | `email`, `displayName`, `password` | `201`, cadastro público PENDING e solicitação de confirmação. |
| `POST /api/users` | `email`, `displayName`, `password` | `201`, criação administrativa de usuário PENDING e Location. |
| `GET /api/users/by-id?id=...` | UUID | `200` ou `404`. |
| `GET /api/users/by-email?email=...` | E-mail | `200` ou `404`. |
| `GET /api/users/email-availability?email=...` | E-mail | `200`, `available`. |
| `GET /api/users?status=PENDING&page=0&size=20` | Status opcional; página a partir de zero, tamanho de 1 a 100 | `200`, usuários e dados da página. |
| `PUT /api/users/email` | `userId`, `email` | `200` ou `404`. Alterar o e-mail retorna o usuário a `PENDING`. |
| `PUT /api/users/password` | `userId`, `currentPassword`, `newPassword` | `200`, ID e data da senha; exige confirmação da senha atual. |
| `POST /api/users/password-recovery` | `email` | `202`, solicita código de recuperação com resposta genérica. |
| `POST /api/users/password-recovery/confirm` | `email`, `code`, `newPassword` | `204`, redefine a senha após confirmar o código. |
| `POST /api/users/block` | `userId` no corpo JSON | `200` ou `404`. |
| `POST /api/users/unblock` | `userId` no corpo JSON | `200` ou `404`. |
| `POST /api/users/deactivate` | `userId` no corpo JSON | `200` ou `404`. |
| `POST /api/users/deletion` | `userId` no corpo JSON | `202`, agenda exclusão para 30 dias depois. |
| `POST /api/users/deletion/cancellation` | E-mail | `202`, solicita código de cancelamento. |
| `POST /api/users/deletion/cancellation/confirm` | E-mail e código | `204`, cancela agendamento vigente e restaura o estado anterior. |
| `POST /api/users/email-verifications` | `email` ou `userId` no corpo JSON | Via `email`, retorna `202` sem corpo e envia o código quando elegível. Via `userId`, retorna `202` com `expiresAt` após o envio. |
| `POST /api/users/email-verifications/confirm` | `email` ou `userId`, mais `code` de oito dígitos | Ativa o usuário. Via `email`, retorna `204`. Via `userId`, retorna `200` com o usuário. |
| `GET /users/verify?id=...&code=...` | Link recebido por e-mail | Formulário HTML de confirmação. Não ativa o usuário. |
| `POST /users/verify` | Formulário com `userId` e `code` | Confirma o código e mostra a ativação. |
| `POST /internal/users/deletions/process` | Corpo opcional com `batchSize`, padrão 100, de 1 a 500 | Contagens de processamento. |

Respostas de usuário contêm identidade, e-mail, nome de exibição, status, datas e versão. Elas não expõem histórico interno de status nem códigos ou resumos de verificação. A listagem é paginada no banco; não inclui total de registros.

Não existe rota para exclusão imediata nem ação HTTP `ACTIVATE`. Uma consulta sem resultado termina normalmente no repositório; o endpoint individual responde `404`. E-mails duplicados e conflitos de estado/versão retornam `409`; entradas inválidas, `400`; falhas técnicas de banco ou provedor de e-mail, `503`. Erros usam `ProblemDetail`, sem mensagens brutas de dependências.

## Confirmação de e-mail

1. Crie o usuário. Ele começa como `PENDING`, sem acesso.
2. Solicite a verificação na rota correspondente. O SendPulse recebe o código e uma URL com UUID do usuário e código.
3. Envie o código para a rota de confirmação ou abra a URL e confirme no formulário. Somente a confirmação válida muda o usuário para `ACTIVE`.

O código é uma string de **oito dígitos**, preservando zeros à esquerda, gerada com `SecureRandom`. Vale por 15 minutos, com no máximo cinco tentativas incorretas e intervalo mínimo de um minuto entre envios. Após atingir o limite, novo envio só é permitido quando o desafio expirar. Expirado ou já consumido retorna `410`; limite de tentativas ou de reenvio retorna `429`. Um novo envio substitui o desafio anterior.

O banco armazena somente HMAC-SHA-256 vinculado ao UUID, e-mail canônico e código, com segredo configurável; não armazena o código em texto puro. A comparação usa `MessageDigest.isEqual`. O relógio é obtido internamente, sem data fornecida pelo cliente.

Somente usuários `PENDING` ou `INACTIVE` podem solicitar e confirmar a verificação. Bloqueio e exclusão agendada impedem ativação. Alterar o e-mail de um usuário ativo exige nova verificação e invalida o desafio ligado ao endereço anterior. Desbloquear preserva o estado anterior, sem ativação implícita.

A persistência de tentativa incorreta é confirmada antes do erro HTTP. Ativar o usuário e consumir o desafio ocorrem na mesma transação, com controle de versão para impedir reutilização e atualizações concorrentes perdidas. A requisição HTTP acontece depois de persistir o desafio; rejeição pelo provedor ou falha de comunicação retorna `503` e um novo pedido respeita o intervalo de reenvio. Não há fila ou outbox de e-mail nesta etapa.

Abrir o link com `GET` não modifica estado: leitores automáticos de e-mail não consomem o código. A página e a resposta de confirmação usam `Cache-Control: no-store` e `Referrer-Policy: no-referrer`.

## Recuperação de senha

O desafio de recuperação separado da confirmação de cadastro é descrito em [Senhas nas features de usuários](users-passwords.md#recuperação-de-senha). Limites compartilhados por conta restringem apenas a recuperação. O cancelamento de exclusão continuará exigindo sessão autenticada quando a camada de autenticação for integrada, sem código de e-mail.

## Exclusão definitiva por webhook

O Upstash QStash dispara `POST /internal/users/deletions/process` a cada hora (CRON `0 * * * *`) com o corpo `{"batchSize":500}`. O prazo de cada usuário é de 30 dias completos a partir da solicitação. O agendamento fica fora do processo Java e pode despertar o Web Service gratuito do Render. Falhas temporárias recebem até três retentativas; chamadas não processadas podem ser recuperadas nas próximas execuções. A configuração reserva uma franquia básica de 24 entregas por dia, além de retentativas.

O endpoint recebe a assinatura JWT em `Upstash-Signature` e verifica HMAC-SHA-256 (`HS256`), emissor `Upstash`, URL exata de destino, expiração, instante de validade inicial e SHA-256 do corpo bruto HTTP antes de despachar o comando. Solicitações sem uma assinatura válida recebem `401`. A URL configurada é usada na validação em vez de confiar nos cabeçalhos de host ou proxy da requisição. O prazo é sempre verificado no banco, independentemente da autenticação ou repetição de entregas.

### Configuração do job

No painel QStash, selecione uma região e copie as chaves de assinatura atual e próxima. Configure no backend:

| Variável | Finalidade |
| --- | --- |
| `QSTASH_CURRENT_SIGNING_KEY` | Chave atual para validar assinaturas JWT. |
| `QSTASH_NEXT_SIGNING_KEY` | Próxima chave para permitir rotação sem janela de indisponibilidade. |
| `QSTASH_DELETION_WEBHOOK_URL` | URL HTTPS pública exata, incluindo `/internal/users/deletions/process`. |

As chaves devem permanecer fora do Git e dos logs, incluindo ambientes locais. Caso falte uma chave ou a URL, o webhook rejeita as chamadas. Após implantar a API, configure `QSTASH_TOKEN` e, quando necessário, `QSTASH_URL` com o endpoint oficial da mesma região, no ambiente administrativo e execute o script do projeto:

```powershell
.\scripts\configure-deletion-job.ps1
```

O script cria ou atualiza o agendamento `simubank-user-deletion-hourly`, com `POST`, lote 500 e timeout de 120 segundos para tolerar a inicialização do Render Free. Reexecutá-lo atualiza o agendamento identificado pela mesma ID. Confira no painel a URL, a frequência e as entregas. A rota aceita corpo vazio assinado com lote padrão de 100, ou `batchSize` de 1 a 500.

### Rotação de chaves do webhook

A chave atual assina as mensagens. A aplicação também aceita assinaturas válidas pela próxima chave para preparar a rotação. Ao usar **Roll keys** no painel da região QStash, a próxima chave torna-se a atual e o provedor gera uma nova próxima chave. Atualize ambas as variáveis de ambiente na implantação, preservando o par ativo indicado pelo painel. Se houver uma chave comprometida, rotacione e atualize as variáveis sem demora. A validação rejeita assinaturas expiradas, adulteradas ou feitas por chaves fora do par configurado. A lista de IPs do QStash pode ser usada como proteção adicional, mediante atualização e validação correta do IP de origem; a autenticidade é garantida pela assinatura.

Referências [assinatura QStash](https://upstash.com/docs/qstash/howto/signature), [rotação](https://upstash.com/docs/qstash/howto/roll-signing-keys), [criação de agendamentos](https://upstash.com/docs/qstash/api-reference/schedules/create-a-schedule) e [endereços IPv4](https://upstash.com/docs/api-reference/qstash/get-qstash-ipv4-addresses).

### Processamento e consistência

O endpoint não recebe IDs para exclusão nem datas de corte. Seleciona somente `DELETION_SCHEDULED` cujo prazo de 30 dias venceu no relógio do servidor. `UserDeletionRepository` é a porta específica; `BaseRepository.deleteById` continua proibido.

A exclusão é um comando condicional R2DBC que revalida UUID, versão, status e prazo no banco. Cancelamento ou alteração concorrente faz o candidato ser ignorado. Chamadas repetidas ou simultâneas não removem o mesmo usuário duas vezes. A chave estrangeira de `user_email_verifications` usa `ON DELETE CASCADE` para remover também o desafio.

A resposta contém `scanned`, `deleted`, `skipped`, `failed` e `batchLimitReached`. Um lote cheio indica que outras chamadas podem ser necessárias; o excedente continua elegível nas próximas execuções. Falhas individuais não impedem os demais itens e retornam `503` com contagens; o QStash pode repetir. Erro ao selecionar candidatos também gera `503`.

## SendPulse SMTP e variáveis de ambiente

`VerificationUserEmailSender` monta um `EmailMessage` e delega ao `EmailSender` do shared. `SendPulseEmailSender` envia e-mail MIME UTF-8 autenticado pelo SMTP do SendPulse. Veja [SendPulse SMTP](sendpulse.md) para credenciais obrigatórias, TLS, timeouts, workers limitados e testes SMTP locais. `USERS_VERIFICATION_SECRET` e `USERS_PUBLIC_BASE_URL` continuam obrigatórios para os resumos de códigos e URLs de confirmação.

Para execução local, inicie PostgreSQL com `docker compose --env-file .env up -d postgres`, configure no processo Java as variáveis obrigatórias de banco, SMTP, verificação e pepper e execute:

```powershell
.\mvnw.cmd -pl application -am package -DskipTests
java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar
```

## Verificação

Execute `.\mvnw.cmd clean verify` com Java 21 e Docker. Os testes usam PostgreSQL isolado por Testcontainers e SMTP autenticado local com GreenMail; não enviam e-mails reais nem usam credenciais reais. Cobrem rotas HTTP, envios SMTP, estado inicial pendente, confirmação e reutilização, tentativas e expiração, mudança de e-mail, consultas, conflitos, agendamento, cancelamento concorrente, exclusão física e cascata, rollback de ativação com versão obsoleta isolamento do domínio, conteúdo MIME e autenticação e ausência de valores sensíveis nos erros e logs de e-mail. A entrega real com uma conta SendPulse configurada deve ser validada separadamente.

Veja [Senhas de usuários](users-passwords.md) para política, operações do agregado, confirmação da senha atual e migração de registros antigos.

## Operações do ciclo de vida

Cada operação tem seu próprio request, response, comando, mapper, endpoint e handler em `application/features/blockuser`, `unblockuser` ou `deactivateuser`. `application/models` contém o DTO de leitura `UserDetails`, compartilhado pelas respostas. Não existe comando genérico para alterar status nem corpo `action`: os handlers invocam diretamente `block()`, `unblock()` ou `deactivate()` no agregado. Bloquear remove o acesso; desbloquear restaura o estado anterior (um usuário pendente continua pendente); desativar registra a data e remove o acesso. Transições inválidas retornam `409`. A rota antiga `PATCH /api/users/status` foi removida e retorna `404`.

## Contratos explícitos de aplicação

`updateuseremail` contém `UpdateUserEmailHandler` e altera apenas o e-mail por `User.updateEmail`. A entrada contém somente `email`; nome de exibição e credenciais são preservados. Mudar o e-mail canônico retorna o usuário a `PENDING` para verificação. A antiga rota de edição de perfil foi removida.

`getuserspage` contém `GetUsersPageHandler`, cuja query e handler retornam `Mono<Pagination<User>>`. A resposta HTTP contém `pagination: { items, page, size }`, com itens `UserDetails`, índice iniciado em zero e tamanho solicitado (1–100, padrão 20). Páginas vazias preservam esses metadados. Não há contagem total nem indicação de última página inferida de um resultado parcial.

Os dispatchers ficam em `application.dispatch`. O controller advice é `application.exceptionhandlers.UserApiExceptionHandler`. Esses pacotes não representam features.

## Transporte do ID do usuário

Operações de ciclo de vida POST e PUT recebem o UUID `userId` no corpo JSON. O cancelamento de exclusão recebe `email` na solicitação e `email` e `code` na confirmação. Os mappers constroem comandos exclusivamente a partir da request validada. Consultas recebem identificadores pela URL: `GET /api/users/by-id?id=<uuid>` e o link de verificação `/users/verify?id=<uuid>&code=<code>`. O formulário HTML de confirmação envia `userId` e `code` no corpo. IDs ausentes ou malformados retornam `400`.

## Decisões de nuvem e autenticação

O envio usa SendPulse SMTP e o cadastro por e-mail cria `PENDING`. A integração planejada de Firebase Authentication com Google criará usuários automaticamente como `ACTIVE` após validar a identidade. O login local e as sessões estão descritos no [módulo de autenticação](authentication.md). Veja [Provedores e arquitetura de nuvem](cloud-platform.md).
