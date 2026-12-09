# Features de usuários e confirmação de e-mail

**Português (Brasil)** | [English (US)](en-us/users-features.md)

## Organização

Cada caso de uso fica em `apis/users/.../application/features/<feature>/`, com endpoint, request/response próprios, mapper, comando ou query e seu handler. `UserCommandDispatcher` e `UserQueryDispatcher` encaminham o contrato compartilhado ao handler registrado. Todos os handlers retornam `Mono<T>`; a listagem retorna `Mono<List<User>>` e o mapper produz o DTO HTTP.

O domínio contém as regras de ciclo de vida e de verificação. Features usam portas; adapters de persistência, API HTTP do SimpleMail e geração de códigos implementam essas portas. A pasta `adapters.persistence.jpa` contém apenas os detalhes JPA usados pelos adapters em `adapters.persistence`. As chamadas JPA são bloqueantes e executadas em scheduler limitado próprio, fora das threads do WebFlux. O SimpleMail usa `WebClient` reativo, com timeout configurável e sem scheduler de e-mail bloqueante.

Esta etapa não implementa autenticação, conforme o escopo combinado.

## Rotas

| Método e rota | Entrada | Resultado |
| --- | --- | --- |
| `POST /api/users` | `email`, `displayName`, `password` | `201`, usuário `PENDING` e `Location`. |
| `GET /api/users/{userId}` | UUID | `200` ou `404`. |
| `GET /api/users/by-email?email=...` | E-mail | `200` ou `404`. |
| `GET /api/users/email-availability?email=...` | E-mail | `200`, `available`. |
| `GET /api/users?status=PENDING&page=0&size=20` | Status opcional; página a partir de zero, tamanho de 1 a 100 | `200`, usuários e dados da página. |
| `PUT /api/users/{userId}` | `email`, `displayName` | `200` ou `404`. Alterar o e-mail retorna o usuário a `PENDING`. |
| `PUT /api/users/{userId}/password` | `currentPassword`, `newPassword` | `200`, ID e data da senha; exige confirmação da senha atual. |
| `POST /api/users/{userId}/block` | Sem corpo | `200` ou `404`. |
| `POST /api/users/{userId}/unblock` | Sem corpo | `200` ou `404`. |
| `POST /api/users/{userId}/deactivate` | Sem corpo | `200` ou `404`. |
| `POST /api/users/{userId}/deletion` | Sem corpo | `202`, agenda exclusão para 90 dias depois. |
| `DELETE /api/users/{userId}/deletion` | Sem corpo | `200`, cancela agendamento e restaura o estado anterior. |
| `POST /api/users/{userId}/email-verifications` | Sem corpo | `202`, envia e-mail e retorna apenas `expiresAt`. |
| `POST /api/users/{userId}/email-verifications/confirm` | `code`, string de oito dígitos | `200`, usuário `ACTIVE`. |
| `GET /users/verify?userId=...&code=...` | Link recebido por e-mail | Formulário HTML de confirmação. Não ativa o usuário. |
| `POST /users/verify` | Formulário com `userId` e `code` | Confirma o código e mostra a ativação. |
| `POST /internal/users/deletions/process` | Corpo opcional com `batchSize`, padrão 100, de 1 a 500 | Contagens de processamento. |

Respostas de usuário contêm identidade, e-mail, nome de exibição, status, datas e versão. Elas não expõem histórico interno de status nem códigos ou resumos de verificação. A listagem é paginada no banco; não inclui total de registros.

Não existe rota para exclusão imediata nem ação HTTP `ACTIVATE`. Uma consulta sem resultado termina normalmente no repositório; o endpoint individual responde `404`. E-mails duplicados e conflitos de estado/versão retornam `409`; entradas inválidas, `400`; falhas técnicas de banco ou provedor de e-mail, `503`. Erros usam `ProblemDetail`, sem mensagens brutas de dependências.

## Confirmação de e-mail

1. Crie o usuário. Ele começa como `PENDING`, sem acesso.
2. Solicite a verificação na rota correspondente. O SimpleMail recebe o código e uma URL com UUID do usuário e código.
3. Envie o código para a rota de confirmação ou abra a URL e confirme no formulário. Somente a confirmação válida muda o usuário para `ACTIVE`.

O código é uma string de **oito dígitos**, preservando zeros à esquerda, gerada com `SecureRandom`. Vale por 15 minutos, com no máximo cinco tentativas incorretas e intervalo mínimo de um minuto entre envios. Após atingir o limite, novo envio só é permitido quando o desafio expirar. Expirado ou já consumido retorna `410`; limite de tentativas ou de reenvio retorna `429`. Um novo envio substitui o desafio anterior.

O banco armazena somente HMAC-SHA-256 vinculado ao UUID, e-mail canônico e código, com segredo configurável; não armazena o código em texto puro. A comparação usa `MessageDigest.isEqual`. O relógio é obtido internamente, sem data fornecida pelo cliente.

Somente usuários `PENDING` ou `INACTIVE` podem solicitar e confirmar a verificação. Bloqueio e exclusão agendada impedem ativação. Alterar o e-mail de um usuário ativo exige nova verificação e invalida o desafio ligado ao endereço anterior. Desbloquear preserva o estado anterior, sem ativação implícita.

A persistência de tentativa incorreta é confirmada antes do erro HTTP. Ativar o usuário e consumir o desafio ocorrem na mesma transação, com controle de versão para impedir reutilização e atualizações concorrentes perdidas. A requisição HTTP acontece depois de persistir o desafio; rejeição pelo provedor ou falha de comunicação retorna `503` e um novo pedido respeita o intervalo de reenvio. Não há fila ou outbox de e-mail nesta etapa.

Abrir o link com `GET` não modifica estado: leitores automáticos de e-mail não consomem o código. A página e a resposta de confirmação usam `Cache-Control: no-store` e `Referrer-Policy: no-referrer`.

## Exclusão definitiva por webhook

Um cronjob, consumidor de mensageria ou outro processo pode chamar:

```sh
curl -X POST http://localhost:8080/internal/users/deletions/process \
  -H 'Content-Type: application/json' -d '{"batchSize":100}'
```

O endpoint não recebe IDs para exclusão nem datas de corte. Seleciona somente `DELETION_SCHEDULED` cujo prazo de 90 dias venceu no relógio do servidor. `UserDeletionRepository` é a porta específica; `BaseRepository.deleteById` continua proibido.

A exclusão é um comando condicional JPA que revalida UUID, versão, status e prazo no banco. Cancelamento ou alteração concorrente faz o candidato ser ignorado. Chamadas repetidas ou simultâneas não removem o mesmo usuário duas vezes. A chave estrangeira de `user_email_verifications` usa `ON DELETE CASCADE` para remover também o desafio.

A resposta contém `scanned`, `deleted`, `skipped`, `failed` e `batchLimitReached`. Lote cheio indica que outra chamada pode ser necessária; não garante que existam mais itens. Falhas individuais não impedem os demais itens e geram `503` com contagens; o chamador pode repetir. Erro ao selecionar candidatos também gera `503`. Nenhum agendador ou broker é iniciado pela aplicação nesta etapa.

## SimpleMail e variáveis de ambiente

`VerificationUserEmailSender` implementa `UserEmailSender` e monta um `EmailMessage` para a [porta `EmailSender` do shared](shared.md#envio-de-e-mail-compartilhado). A implementação `shared.adapters.email.simplemail.SimpleMailEmailSender` cuida da [API HTTP do SimpleMail](https://www.simplemail.dev/). Os exemplos públicos documentam requisições JSON `POST` autenticadas pelo header `token`. O adapter envia `recipient`, `sender`, `subject`, `dev_mode` e `variables` do template, incluindo o código em `body_text` e o link de confirmação em `cta_url`. Nenhum SDK Java é presumido: a integração usa Spring WebClient.

Configure em `SIMPLEMAIL_API_URL` o endpoint exato disponibilizado pela sua conta SimpleMail; o exemplo público usa um placeholder para esse endereço. Nenhum endpoint inventado ou dado real da conta fica no código. Resposta `2xx` indica aceitação da requisição, não entrega confirmada na caixa de entrada. Status diferente de `2xx`, timeout e falha de conexão retornam `503` sanitizado. Corpos de resposta e mensagens de exceptions do provedor são descartados; não há repetição automática, evitando envios duplicados.

| Variável | Uso |
| --- | --- |
| `SIMPLEMAIL_API_URL` | Obrigatório, endpoint exato da API disponibilizado pela sua conta. |
| `SIMPLEMAIL_API_KEY` | Obrigatória, chave privada enviada somente pelo header `token`. |
| `SIMPLEMAIL_SENDER_EMAIL` | Obrigatório, remetente configurado no provedor. |
| `USERS_PUBLIC_BASE_URL` | Obrigatória, URL pública da aplicação usada nos links de confirmação. |
| `USERS_VERIFICATION_SECRET` | Obrigatório, pelo menos 32 caracteres. Alterá-lo invalida os resumos de verificação existentes. |
| `SIMPLEMAIL_DEV_MODE` | Padrão `false`. Configure explicitamente para usar o modo de desenvolvimento do provedor. |
| `SIMPLEMAIL_TIMEOUT` | Duração positiva; padrão `5s`. |

Endpoint, chave, remetente, URL pública e segredo de verificação não possuem valores padrão na aplicação. Valores vazios ou ausentes impedem a inicialização. URLs remotas exigem HTTPS e rejeitam credenciais embutidas, query e fragmento. HTTP é permitido somente em servidores de desenvolvimento/teste em loopback.

Forneça os valores no ambiente da aplicação, preferencialmente pelo gerenciador de segredos da plataforma de deploy. `.env.example` lista os nomes com campos sensíveis vazios; `.env` e `.env.*` continuam ignorados pelo Git. Compose não exporta `.env` para o processo Java. Usuário e senhas de banco também devem vir de variáveis de ambiente, sem credenciais padrão.

Para execução local, inicie o MySQL com `docker compose --env-file .env up -d mysql`, configure as variáveis obrigatórias no ambiente do processo Java e execute:

```powershell
.\mvnw.cmd package '-DskipTests' '-DskipITs'
java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar
```

SMTP e Mailpit deixam de fazer parte da aplicação. Logs do adapter de e-mail contêm somente provedor, identificador da operação, resultado (`started`, `accepted`, `failed`, `cancelled`) e classe do erro. Não contêm chaves, endereços, códigos, links de confirmação, payloads ou corpos de resposta do provedor. Logs do cliente HTTP e dos codecs são desabilitados na configuração Log4j2 fornecida. Cancelar uma assinatura não revoga uma requisição já aceita pelo provedor.

## Verificação

Execute `.\mvnw.cmd clean verify` com Java 21 e Docker. Os testes usam MySQL isolado por Testcontainers e um servidor HTTP no processo simulando o contrato documentado do SimpleMail; não enviam e-mails reais nem usam credenciais reais. Cobrem rotas HTTP, requisições HTTP ao provedor, estado inicial pendente, confirmação e reutilização, tentativas e expiração, mudança de e-mail, consultas, conflitos, agendamento, cancelamento concorrente, exclusão física e cascata, rollback de ativação com versão obsoleta isolamento do domínio, mapeamento do header/payload e ausência de valores sensíveis nos erros e logs de e-mail. A entrega real com uma conta SimpleMail configurada deve ser validada separadamente.

Veja [Senhas de usuários](users-passwords.md) para política, operações do agregado, confirmação da senha atual e migração de registros antigos.

## Operações do ciclo de vida

Cada operação tem seu próprio request, response, comando, mapper, endpoint e handler em `application/features/blockuser`, `unblockuser` ou `deactivateuser`. `application/models` contém o DTO de leitura `UserDetails`, compartilhado pelas respostas. Não existe comando genérico para alterar status nem corpo `action`: os handlers invocam diretamente `block()`, `unblock()` ou `deactivate()` no agregado. Bloquear remove o acesso; desbloquear restaura o estado anterior (um usuário pendente continua pendente); desativar registra a data e remove o acesso. Transições inválidas retornam `409`. A rota antiga `PATCH /api/users/{userId}/status` foi removida e retorna `404`.
