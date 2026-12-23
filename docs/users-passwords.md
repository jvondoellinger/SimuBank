# Senhas nas features de usuários

**Português (Brasil)** | [English (US)](en-us/users-passwords.md)

## Cadastro

`POST /api/users` recebe `email`, `displayName` e `password` obrigatórios. O caso de uso valida os dados e a unicidade do e-mail, chama `shared.passwords.PasswordHasher`, define a credencial pelo agregado e salva o usuário como `PENDING`.

A senha inicial segue a política de 15 a 128 unidades UTF-16, não vazia, com Unicode válido e espaços permitidos. Não exige letras maiúsculas, números ou caracteres especiais e não normaliza ou remove espaços. A política fica em `domain.policies.UserPasswordPolicy` e também é aplicada quando o comando é chamado sem passar pelo HTTP. Esta etapa não implementa consulta a bases de senhas comprometidas.

O parâmetro `password` é somente de entrada. A resposta continua usando `UserDetails` e não inclui senha ou hash. O fluxo de confirmação de e-mail continua responsável por mudar `PENDING` para `ACTIVE`; criar ou trocar senha não ativa o usuário.

## Troca de senha

`PUT /api/users/password` recebe `userId`, `currentPassword` e `newPassword`. O endpoint tem request, response, mapper, command e handler próprios no slice `changeuserpassword`, registrado no `UserCommandDispatcher`.

O handler carrega o usuário, verifica o status e a existência de credencial, confirma a senha atual pelo serviço compartilhado e gera um novo hash para a nova senha. A nova senha deve seguir a política e ser diferente da atual. A gravação usa a versão lida no início; uma atualização concorrente resulta em conflito, sem sobrescrever a credencial mais recente.

A resposta `200` contém somente `userId` e `passwordUpdatedAt`, com `Cache-Control: no-store`.

| Condição | Resposta |
| --- | --- |
| Usuário ausente | `404`, sem exception de repositório. |
| Senha atual incorreta | `403`, código `INVALID_CURRENT_PASSWORD`. |
| Dados inválidos, senha nova fora da política ou igual à atual | `400`. |
| `BLOCKED`, `INACTIVE`, `DELETION_SCHEDULED` ou usuário sem credencial | `409`. |
| Atualização concorrente com versão antiga | `409`. |
| Falha técnica de hash ou persistência | `503`, sem dados secretos. |

A troca é permitida somente em `PENDING` e `ACTIVE` e mantém o status. A rota de e-mail `PUT /api/users/email` recebe `userId` e e-mail; ela não altera credenciais.

Autenticação de sessão permanece em uma etapa futura. A troca normal exige a senha atual; a recuperação usa um desafio separado por e-mail. As rotas que transportam senhas devem usar HTTPS no ambiente de produção.

## Recuperação de senha

Assim como o cadastro e a troca de senha, a recuperação usa `PasswordHasher`, com Argon2id, salt aleatório por hash e pepper secreto por pré-hash HMAC-SHA-256. A senha nova segue a mesma política, permanece fora de logs e respostas, e substitui a credencial somente após confirmação válida.

| Rota | Corpo JSON | Resultado |
| --- | --- | --- |
| `POST /api/users/password-recovery` | `email` | `202` sem corpo, inclusive para contas ausentes, inelegíveis ou limitadas. |
| `POST /api/users/password-recovery/confirm` | `email`, `code`, `newPassword` | `204` após redefinir a senha. |

Somente usuários `ACTIVE`, com e-mail confirmado, são elegíveis. A solicitação envia um código de oito dígitos com validade de 15 minutos. O código de recuperação tem digest separado do código de ativação, vinculado ao UUID e e-mail do usuário. O desafio guarda também a versão da conta; alteração de e-mail, senha ou estado invalida o código anterior.

### Limites de recuperação

- Até três solicitações e cinco códigos incorretos por conta em uma janela de uma hora contada da primeira solicitação.
- Intervalo mínimo de um minuto entre envios de código. Reenvio na mesma janela substitui o código sem zerar as tentativas anteriores.
- Ao esgotar o limite, a recuperação fica temporariamente indisponível. Uma nova solicitação após a janela reinicia os contadores. O status da conta e a senha existente continuam válidos para o acesso normal.
- Código incorreto ou vinculado a estado antigo retorna `400 INVALID_CODE`, código expirado retorna `410 EXPIRED`, código já consumido retorna `410 ALREADY_USED` quando o vínculo ainda é válido, e excesso de tentativas retorna `429 TOO_MANY_ATTEMPTS`.

A chamada de solicitação retorna a mesma resposta HTTP para contas existentes e inexistentes. O rate limiting por IP e a autenticação de sessão ficam para a camada de autenticação. A recuperação não altera o status da conta. A confirmação consome o desafio e redefine a senha em uma única transação, serializando operações concorrentes por usuário. Após o sucesso, envia-se um aviso por e-mail de que a credencial foi modificada. Se a entrega desse aviso falhar, a senha redefinida permanece válida. A invalidação de sessões será implementada com a autenticação.

A tabela PostgreSQL `simubank.user_password_recoveries` persiste digest, datas, versão da conta e contadores. Todas as instâncias que utilizam o mesmo PostgreSQL e `USERS_VERIFICATION_SECRET` compartilham o limite. A aplicação não persiste o código em texto puro. O envio utiliza a porta `UserEmailSender` e o `EmailSender` do shared.

## Agregado e domínio

`PasswordHash` é um objeto de valor opaco, com limite de 512 caracteres ASCII imprimíveis e `toString()` redigido. O domínio recebe somente esse objeto codificado; a senha em texto puro não é armazenada no agregado.

`User.createPassword(PasswordHash)` define a primeira credencial e rejeita substituir uma existente. `User.changePassword(PasswordHash)` exige uma credencial existente; a verificação da senha atual acontece no caso de uso, antes dessa operação. `User.recoverPassword(PasswordHash)` define uma nova credencial após a verificação do desafio para um usuário `ACTIVE`. As três operações usam `UserOperation` e o relógio interno, sem parâmetro `now`.

`passwordUpdatedAt` registra a criação ou troca da credencial e também atualiza `updatedAt`. `UserState` carrega o hash e sua data para persistência/restauração, exigindo que ambos sejam nulos ou ambos estejam presentes e que a data faça parte do histórico do usuário. A representação textual de `PasswordHash` oculta seu valor.

## Persistência e migração

A baseline PostgreSQL `V1__create_users_and_email_verifications.sql` cria `password_hash` (`VARCHAR(512)`) e `password_updated_at` (`TIMESTAMP(6) WITH TIME ZONE`) no schema `simubank`. O mapper R2DBC preserva o valor e normaliza a precisão temporal. O adapter delega gravações ao Spring Data R2DBC com locking otimista. A migration MySQL V3 permanece somente como histórico.

A migração mantém registros anteriores com ambos os campos nulos, sem gerar senhas padrão ou tentar inventar hashes. O cadastro HTTP novo sempre define uma credencial antes de persistir. Usuários antigos sem credencial não podem usar a rota de troca. Se estiverem `ACTIVE`, a recuperação por e-mail pode definir a credencial após a prova de posse do e-mail.

O hash pertence à própria linha do usuário e é removido junto dela no webhook de exclusão vencida. Alteração de perfil, confirmação de e-mail, bloqueio, cancelamento de exclusão e demais operações preservam a credencial.

## Proteção e verificação

O [serviço compartilhado](password-hashing.md) usa Argon2id, salt aleatório e pepper obrigatório por ambiente. Mantém o padrão de 19 MiB, duas iterações, paralelismo um e um worker configurável.

Requests e commands ocultam seu conteúdo em `toString()`; campos de senha têm serialização somente de entrada. Buffers temporários `char[]` dos handlers são limpos ao encerrar o processamento. Strings imutáveis dos requests dependem do coletor de lixo. Senha, hash e pepper não são incluídos em respostas, mensagens de erro ou logs da aplicação.

Execute `.\mvnw.cmd clean verify` com Java 21 e Docker. Os testes verificam invariantes do agregado, política, campos redigidos, ordem verificação/hash/gravação, falhas sem persistência, migração/esquema, persistência real, concorrência e rotas HTTP com o Argon2id real.
