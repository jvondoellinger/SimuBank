# Features de usuários e confirmação de e-mail

**Português (Brasil)** | [English (US)](en-us/users-features.md)

## Organização

Cada caso de uso fica em `apis/users/.../features/<feature>/`, com endpoint, request/response próprios, mapper, comando ou query e seu handler. `UserCommandDispatcher` e `UserQueryDispatcher` encaminham o contrato compartilhado ao handler registrado. Todos os handlers retornam `Mono<T>`; a listagem retorna `Mono<List<User>>` e o mapper produz o DTO HTTP.

O domínio contém as regras de ciclo de vida e de verificação. Features usam portas; adapters de persistência, SMTP e geração de códigos implementam essas portas. A pasta `adapters.persistence.jpa` contém apenas os detalhes JPA usados pelos adapters em `adapters.persistence`. As chamadas JPA e SMTP são bloqueantes e executadas em schedulers limitados próprios, fora das threads do WebFlux.

Esta etapa não implementa autenticação, conforme o escopo combinado.

## Rotas

| Método e rota | Entrada | Resultado |
| --- | --- | --- |
| `POST /api/users` | `email`, `displayName` | `201`, usuário `PENDING` e `Location`. |
| `GET /api/users/{userId}` | UUID | `200` ou `404`. |
| `GET /api/users/by-email?email=...` | E-mail | `200` ou `404`. |
| `GET /api/users/email-availability?email=...` | E-mail | `200`, `available`. |
| `GET /api/users?status=PENDING&page=0&size=20` | Status opcional; página a partir de zero, tamanho de 1 a 100 | `200`, usuários e dados da página. |
| `PUT /api/users/{userId}` | `email`, `displayName` | `200` ou `404`. Alterar o e-mail retorna o usuário a `PENDING`. |
| `PATCH /api/users/{userId}/status` | `action`: `BLOCK`, `UNBLOCK` ou `DEACTIVATE` | `200` ou `404`. |
| `POST /api/users/{userId}/deletion` | Sem corpo | `202`, agenda exclusão para 90 dias depois. |
| `DELETE /api/users/{userId}/deletion` | Sem corpo | `200`, cancela agendamento e restaura o estado anterior. |
| `POST /api/users/{userId}/email-verifications` | Sem corpo | `202`, envia e-mail e retorna apenas `expiresAt`. |
| `POST /api/users/{userId}/email-verifications/confirm` | `code`, string de oito dígitos | `200`, usuário `ACTIVE`. |
| `GET /users/verify?userId=...&code=...` | Link recebido por e-mail | Formulário HTML de confirmação. Não ativa o usuário. |
| `POST /users/verify` | Formulário com `userId` e `code` | Confirma o código e mostra a ativação. |
| `POST /internal/users/deletions/process` | Corpo opcional com `batchSize`, padrão 100, de 1 a 500 | Contagens de processamento. |

Respostas de usuário contêm identidade, e-mail, nome de exibição, status, datas e versão. Elas não expõem histórico interno de status nem códigos ou resumos de verificação. A listagem é paginada no banco; não inclui total de registros.

Não existe rota para exclusão imediata nem ação HTTP `ACTIVATE`. Uma consulta sem resultado termina normalmente no repositório; o endpoint individual responde `404`. E-mails duplicados e conflitos de estado/versão retornam `409`; entradas inválidas, `400`; falhas técnicas de banco ou SMTP, `503`. Erros usam `ProblemDetail`, sem mensagens brutas de dependências.

## Confirmação de e-mail

1. Crie o usuário. Ele começa como `PENDING`, sem acesso.
2. Solicite a verificação na rota correspondente. O SMTP envia o código e uma URL com UUID do usuário e código.
3. Envie o código para a rota de confirmação ou abra a URL e confirme no formulário. Somente a confirmação válida muda o usuário para `ACTIVE`.

O código é uma string de **oito dígitos**, preservando zeros à esquerda, gerada com `SecureRandom`. Vale por 15 minutos, com no máximo cinco tentativas incorretas e intervalo mínimo de um minuto entre envios. Após atingir o limite, novo envio só é permitido quando o desafio expirar. Expirado ou já consumido retorna `410`; limite de tentativas ou de reenvio retorna `429`. Um novo envio substitui o desafio anterior.

O banco armazena somente HMAC-SHA-256 vinculado ao UUID, e-mail canônico e código, com segredo configurável; não armazena o código em texto puro. A comparação usa `MessageDigest.isEqual`. O relógio é obtido internamente, sem data fornecida pelo cliente.

Somente usuários `PENDING` ou `INACTIVE` podem solicitar e confirmar a verificação. Bloqueio e exclusão agendada impedem ativação. Alterar o e-mail de um usuário ativo exige nova verificação e invalida o desafio ligado ao endereço anterior. Desbloquear preserva o estado anterior, sem ativação implícita.

A persistência de tentativa incorreta é confirmada antes do erro HTTP. Ativar o usuário e consumir o desafio ocorrem na mesma transação, com controle de versão para impedir reutilização e atualizações concorrentes perdidas. O envio SMTP acontece depois de persistir o desafio; em falha de entrega, a rota retorna `503` e um novo pedido respeita o intervalo de reenvio. Não há fila ou outbox de e-mail nesta etapa.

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

## SMTP e execução local

Com Docker e `.env` preparado conforme [Persistência](users-persistence.md):

```powershell
docker compose --env-file .env up -d mysql mailpit
$env:MYSQL_PASSWORD = 'sua-senha-local'
$env:USERS_VERIFICATION_SECRET = 'substitua-por-um-segredo-aleatorio-de-pelo-menos-32-caracteres'
.\mvnw.cmd package '-DskipTests' '-DskipITs'
java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar
```

Compose não exporta `.env` para o processo Java: configure também no ambiente da aplicação as variáveis alteradas. Mailpit recebe SMTP em `localhost:1025` e permite ler os e-mails em `http://localhost:8025`. Suas portas ficam restritas a `127.0.0.1`.

| Variável | Uso |
| --- | --- |
| `USERS_VERIFICATION_SECRET` | Obrigatório, pelo menos 32 caracteres. Alterá-lo invalida códigos emitidos com o segredo anterior. |
| `USERS_EMAIL_FROM` | Remetente; padrão `no-reply@simubank.local`. |
| `USERS_PUBLIC_BASE_URL` | URL pública usada nos links; padrão `http://localhost:8080`. |
| `SMTP_HOST`, `SMTP_PORT` | Padrões `localhost`, `1025`. |
| `SMTP_USERNAME`, `SMTP_PASSWORD` | Credenciais do servidor configurado; vazias por padrão. |
| `SMTP_AUTH`, `SMTP_STARTTLS` | `false` por padrão para Mailpit; configure conforme seu provedor. |

Conexão, leitura e escrita SMTP têm timeout de cinco segundos. Configure um servidor SMTP real para entrega externa. Logs SLF4J/Log4j2 registram início, conclusão, ausência, cancelamento e falha conforme a operação, sem e-mail, código, URL de confirmação ou mensagem bruta da dependência.

## Verificação

Execute `.\mvnw.cmd clean verify` com Java 21 e Docker. Os testes usam bancos MySQL e Mailpit isolados por Testcontainers. Cobrem rotas HTTP, entrega SMTP, estado inicial pendente, confirmação e reutilização, tentativas e expiração, mudança de e-mail, consultas, conflitos, agendamento, cancelamento concorrente, exclusão física e cascata, rollback de ativação com versão obsoleta e isolamento do domínio.
