# Core do módulo de usuários

**Português (Brasil)** | [English (US)](en-us/users.md)

## Responsabilidade

O usuário representa uma identidade de acesso ao SimuBank. Ele não representa um cliente bancário: CPF, endereço, contas, saldo e dados cadastrais de cliente pertencem aos respectivos módulos de negócio.

O core contém o agregado `User`, o objeto de valor `Email`, os enums `UserStatus` e `UserOperation`, o snapshot validado `UserState`, exceptions de domínio e a porta `UserRepository`. A persistência já tem um [adaptador PostgreSQL/R2DBC com logging](users-persistence.md). As [features HTTP](users-features.md) implementam o ciclo de vida, confirmação de e-mail e webhook de exclusão. Criação e troca de credenciais usam o serviço compartilhado de hash; a autenticação de sessão e a proteção das rotas estão descritas no [módulo de autenticação](authentication.md).

## Organização

```text
apis/users/
├── pom.xml
└── src/
    ├── main/java/com/jvond/simubank/apis/users/domain/
    │   ├── aggregates/
    │   │   ├── User.java
    │   │   ├── UserStatus.java
    │   │   ├── UserOperation.java
    │   │   └── UserState.java
    │   ├── valueobjects/
    │   │   └── Email.java
    │   ├── ports/
    │   │   └── UserRepository.java
    │   └── exceptions/
    │       ├── InvalidUserDataException.java
    │       ├── InvalidUserStateException.java
    │       └── ImmediateUserDeletionException.java
    └── test/
```

`simubank-users` depende de `simubank-shared`. A aplicação depende de `simubank-users`. O domínio não depende de Spring ou R2DBC; essas dependências são usadas pelo adaptador e pela configuração. Os tipos reativos ficam na porta; o agregado aplica suas regras de forma síncrona, sem I/O.

A identificação de módulos e os eventos com Spring Modulith continuam como proposta arquitetural. A integração com essa biblioteca não é introduzida neste core.

## Dados do usuário

| Propriedade | Tipo e significado |
| --- | --- |
| `id` | UUID obrigatório, estável e fornecido ao registrar o usuário. |
| `email` | Objeto de valor obrigatório e normalizado. |
| `displayName` | Nome de exibição obrigatório, de 1 a 100 caracteres após remover espaços nas extremidades. |
| `status` | Estado atual do ciclo de vida. |
| `createdAt` | Instante de criação, imutável. |
| `updatedAt` | Instante da última alteração. |
| `deactivatedAt` | Última desativação explícita; permanece disponível após reativar. |
| `deletionRequestedAt` | Instante da solicitação de exclusão, enquanto houver agendamento. |
| `deletionScheduledAt` | Instante a partir do qual a exclusão poderá ser processada. |
| `version` | Versão opcional do estado persistido, transportada por `UserState` para controle de concorrência. |

As datas opcionais são expostas por `Optional<Instant>`. Os estados anteriores ao bloqueio e ao agendamento são preservados internamente para restaurar corretamente o usuário. Não existem setters públicos que permitam alterar o status ou antecipar a exclusão.

## E-mail

`Email` remove espaços nas extremidades e normaliza a caixa com `Locale.ROOT`. Assim, `USER@Example.com` e `user@example.com` representam a mesma identidade de e-mail na aplicação. Não remove pontos ou aliases como `+tag`, pois essas regras dependem do provedor.

A validação aceita o formato convencional ASCII com domínio composto por ao menos dois rótulos, limita o endereço a 254 caracteres e a parte local a 64, e rejeita partes vazias, espaços e rótulos de domínio inválidos. Não é uma verificação de entrega ou de propriedade do endereço; endereços internacionais e formatos especiais não fazem parte desta etapa.

O repositório usa `Email` nas buscas. A unicidade entre usuários é garantida pelo caso de uso e por restrição atômica no adaptador de persistência; uma consulta `existsByEmail` isolada não elimina condições de corrida.

## Status e comportamento

| Status | Acesso | Comportamento do core |
| --- | --- | --- |
| `PENDING` | Não | Estado inicial; permite ativar, bloquear, desativar, alterar e-mail ou agendar exclusão. |
| `ACTIVE` | Sim | Permite alterar e-mail, bloquear, desativar ou agendar exclusão. |
| `BLOCKED` | Não | Permite desbloquear ou agendar exclusão. Não permite contornar o bloqueio por ativação ou desativação. |
| `INACTIVE` | Não | Permite reativar explicitamente ou agendar exclusão. |
| `DELETION_SCHEDULED` | Não | Permite cancelar o agendamento; impede ativação, alteração de e-mail, bloqueio e desativação. |

`canAccess()` só retorna `true` em `ACTIVE`. Isso é uma decisão do domínio, não uma implementação de autenticação ou autorização HTTP. A borda HTTP de autenticação aplica essa decisão antes de permitir operações que exigem acesso ativo.

As operações e seus status permitidos ficam no enum `UserOperation`. `requireStatus(UserOperation)` consulta essa política sem receber strings ou listas de estados nos pontos de chamada. Veja [Limites de dependências do domínio](domain-boundaries.md) para os testes de isolamento do core.

`activate` permite `PENDING` ou `INACTIVE` para `ACTIVE`. A feature de confirmação de e-mail verifica a posse antes dessa operação; nenhuma ação HTTP permite contornar a confirmação.

`unblock` restaura o status anterior ao bloqueio. Um usuário bloqueado quando ainda estava pendente volta a `PENDING`, sem ganhar acesso automaticamente.

`updateEmail` altera somente o e-mail em `PENDING` ou `ACTIVE`. Uma alteração inválida não modifica parcialmente o agregado. Alterar o e-mail canônico define o status como `PENDING` e exige nova confirmação de e-mail.

## Exclusão e desativação

Não existe operação de exclusão imediata no agregado.

`scheduleDeletion()` obtém o instante atual internamente, muda imediatamente o status para `DELETION_SCHEDULED`, remove o acesso e fixa `deletionScheduledAt` em **30 dias completos após a solicitação**, usando `Duration.ofDays(30)` e `Instant`. Isso corresponde a 720 horas e independe de horário de verão.

`isDeletionDue()` consulta o instante atual internamente e só retorna `true` quando o status ainda é `DELETION_SCHEDULED` e a data agendada já chegou. Um instante sequer anterior ao limite não é elegível.

Um segundo agendamento sem cancelamento é rejeitado. Não há parâmetro para escolher ou antecipar a data. `cancelDeletion` restaura o status exato anterior, incluindo um bloqueio, e limpa as datas do agendamento. O fluxo HTTP exige confirmação por código de e-mail antes do vencimento do agendamento. Uma nova solicitação de exclusão inicia um prazo completo de 30 dias.

`deactivate` interrompe o acesso sem remover a identidade ou os dados. Desativação e agendamento são operações distintas.

Nenhuma operação pública do agregado recebe `now`: `register(id, email, displayName)`, `updateEmail(email)`, `activate()`, `block()`, `unblock()`, `deactivate()`, `scheduleDeletion()`, `cancelDeletion()` e `isDeletionDue()` obtêm o horário internamente quando necessário.

O relógio padrão é `Clock.systemUTC()`. Uma fábrica de acesso restrito ao pacote permite controlar o relógio nos testes de fronteira, sem expor datas nos métodos públicos ou esperar 30 dias reais. Se o relógio retroceder para antes de `updatedAt`, uma alteração é rejeitada sem modificar parcialmente o agregado.

### Proteção do delete herdado

Como `UserRepository` estende `BaseRepository<User, UUID>`, ele sobrescreve o método herdado `deleteById` com uma implementação padrão que retorna `Mono.error(new ImmediateUserDeletionException())`, inclusive quando chamado pela referência ao contrato base.

Os futuros adaptadores devem preservar esse bloqueio. Uma interface Java não impede tecnicamente que um adaptador sobrescreva um método padrão; por isso, o contrato proíbe usar essa sobrescrita para excluir usuários e sua conformidade deverá ser verificada na implementação de cada adaptador.

`deleteById` continua proibido após 30 dias. A porta específica `UserDeletionRepository` e o [webhook de exclusão](users-features.md) realizam remoção física com verificação atômica de elegibilidade.

## Porta UserRepository

O repositório estende o contrato compartilhado, mantendo `save`, `findById`, `findAll` e `existsById`, e bloqueando `deleteById`. Acrescenta:

| Método | Retorno | Semântica |
| --- | --- | --- |
| `findByEmail(Email)` | `Mono<User>` | Busca pelo e-mail canônico; completa vazio se não houver usuário. |
| `existsByEmail(Email)` | `Mono<Boolean>` | Indica se o e-mail canônico está em uso. |
| `findPage(UserStatus, int, int)` | `Flux<User>` | Busca paginada no banco; status opcional, página a partir de zero, tamanho de 1 a 100. |
| `findByStatus(UserStatus)` | `Flux<User>` | Busca usuários pelo status; pode completar vazio. |
| `findDueForDeletion(Instant)` | `Flux<User>` | Busca somente usuários em `DELETION_SCHEDULED` cuja data agendada seja igual ou anterior ao limite. Não remove dados. |

Resultados ausentes não são erro. Falhas técnicas seguem `RepositoryReadException` e `RepositoryWriteException` do shared. `ImmediateUserDeletionException` representa uma violação da regra de domínio, não uma falha técnica de escrita.

`R2dbcUserAdapter` implementa a porta e preserva essas semânticas, delegando as buscas ao Spring Data R2DBC. A unicidade de e-mail é garantida por restrição no banco. Veja [Persistência e logs](users-persistence.md) para mapeamento, transações e testes.

## Verificação

Na raiz, execute `.\mvnw.cmd clean verify` no Windows ou `./mvnw clean verify` em outros ambientes, com Java 21 e Docker em execução para os testes PostgreSQL.

Os testes cobrem a fronteira exata dos 30 dias, perda de acesso por status, preservação do estado ao cancelar exclusão ou desbloquear, proibição do delete herdado, validação e normalização do e-mail e rejeição de alterações inválidas sem mutação parcial.

## Features implementadas

Veja [Features de usuários e confirmação de e-mail](users-features.md) para rotas, confirmação de e-mail e exclusão física.

## Credenciais de usuário

`User` inclui `PasswordHash` opcional e `passwordUpdatedAt`. Cadastros HTTP novos inicializam a credencial; usuários legados restaurados podem não ter nenhum dos valores. `createPassword` e `changePassword` usam `UserOperation` e o relógio interno. Nenhum dos métodos recebe texto puro ou muda o status. Veja [Senhas de usuários](users-passwords.md) para o contrato completo.
