# Contratos do módulo shared

**Português (Brasil)** | [English (US)](en-us/shared.md)

## Responsabilidade e dependências

`shared` é um módulo Maven de contratos comuns. A aplicação Spring Boot fica em `application` e depende de `shared`. Os contratos usam Java e Reactor. O módulo também inclui o adapter reutilizável SimpleMail, com Spring WebClient e SLF4J, além do hash de senhas Argon2id com Spring Security Crypto e Bouncy Castle. Os contratos permanecem separados da implementação do provedor, e o shared não depende de módulos de negócio.

Os contratos incluem cinco interfaces, na ordem definida: `Command<T>`, `CommandHandler<T>`, `Query<T>`, `QueryHandler<T>` e `BaseRepository<T, Id>`, além das exceptions de leitura, gravação e execução de comandos e queries. O envio compartilhado adiciona `EmailSender`, `EmailMessage` e `EmailDeliveryException`.

## Command e CommandHandler

Pacote: `com.jvond.simubank.shared.commands`.

```java
public interface Command<T> {
}

public interface CommandHandler<T> {
    Mono<T> handle(Command<T> command);
}
```

`T` é o tipo do resultado. O comando representa uma intenção de alteração do estado de negócio. `Command` é um contrato marcador: o conteúdo de cada comando fica na feature que o declara. O handler retorna um resultado reativo e não deve realizar `block()` ou `subscribe()` para executar a operação.

Falhas próprias da execução do comando são sinalizadas com `CommandExecutionException`. Falhas de portas e exceções de domínio podem preservar o tipo original ao atravessar o handler, sem encapsulamento obrigatório.

## Query e QueryHandler

Pacote: `com.jvond.simubank.shared.queries`.

```java
public interface Query<T> {
}

public interface QueryHandler<T> {
    Mono<T> handle(Query<T> query);
}
```

`T` também é o tipo do resultado. Uma query representa uma consulta sem alterar o estado de negócio. `Query` é um contrato marcador, com implementações nas respectivas features.

Se não houver resultado, o handler retorna `Mono.empty()`. Não encontrar um registro não é erro de query.

Os handlers retornam `Mono<T>` nesta etapa. Não são criados handlers adicionais para `Flux<T>`, nem publishers aninhados como convenção. A modelagem de consultas com múltiplos resultados será definida depois.

## BaseRepository

Pacote: `com.jvond.simubank.shared.repositories`.

```java
public interface BaseRepository<T, Id> {
    Mono<T> save(T entity);
    Mono<T> findById(Id id);
    Flux<T> findAll();
    Mono<Boolean> existsById(Id id);
    Mono<Void> deleteById(Id id);
}
```

`T` representa o tipo persistido e `Id` o tipo de seu identificador. Portas específicas do domínio podem estender esse contrato; adaptadores implementam essas portas. Não há dependência de `ReactiveCrudRepository` ou de uma tecnologia de banco.

| Método | Semântica |
| --- | --- |
| `save` | Persiste e emite a entidade resultante, incluindo eventuais valores atribuídos pela persistência. |
| `findById` | Emite a entidade encontrada; completa vazio se ela não existir. |
| `findAll` | Emite as entidades disponíveis; pode completar sem elementos e não promete ordenação. |
| `existsById` | Emite `true` ou `false` para o identificador informado. |
| `deleteById` | Sinaliza a conclusão da exclusão; identificador inexistente também completa sem valor. |

Falhas devem ser propagadas pelo publisher como sinal de erro. As implementações precisam preservar o fluxo reativo; a assinatura não torna automaticamente não bloqueante um acesso bloqueante.

## Exceptions de repositório, comando e query

Pacote: `com.jvond.simubank.shared.exceptions`. As quatro classes estendem `RuntimeException` e oferecem construtores com mensagem e com mensagem mais causa original.

| Exception | Quando usar |
| --- | --- |
| `RepositoryReadException` | Falha técnica em `findById`, `findAll` ou `existsById`, como indisponibilidade da persistência durante uma leitura. |
| `RepositoryWriteException` | Falha técnica em `save` ou `deleteById`, como falha ao gravar ou excluir dados. |
| `CommandExecutionException` | Falha própria da execução do comando, propagada pelo `Mono` do handler. |
| `QueryExecutionException` | Falha própria da execução da query; ausência de resultado não se enquadra aqui. |

Adaptadores traduzem falhas técnicas de persistência para a exception de leitura ou gravação correspondente, preservando a causa. Falhas vindas de portas podem atravessar o handler de query com o tipo original; não é necessário encapsular novamente uma `RepositoryReadException` em `QueryExecutionException`.

As exceptions são emitidas pelo canal `onError`, por exemplo com `Mono.error(...)`, `Flux.error(...)` ou tradução seletiva via `onErrorMap(...)`. Não se adiciona `throws` às interfaces para representar erros assíncronos. Essas classes e contratos não fazem a tradução automaticamente: ela será implementada nos adaptadores e handlers concretos.

Não encontrar dados completa `findById` e o handler de query com `Mono.empty()`, completa `findAll` com um fluxo vazio, e faz `existsById` emitir `false`. Excluir um identificador inexistente também completa normalmente. Não há exception de “não encontrado”, nem conversão de resultado vazio em erro.

## Envio de e-mail compartilhado

`shared.email.EmailSender` é a porta genérica consumida por qualquer módulo:

```java
public interface EmailSender {
    Mono<Void> send(EmailMessage message);
}
```

`EmailMessage` contém `recipient`, `subject` e `body`, com `applicationUrl`, `actionText` e `actionUrl` opcionais. O construtor de três argumentos permite mensagens sem ação. Texto e URL da ação devem ser fornecidos juntos. O modelo não conhece usuários, códigos de verificação ou o provedor. Valida campos obrigatórios, rejeita caracteres de controle nos cabeçalhos e credenciais em URLs; sua representação `toString()` oculta o conteúdo.

`shared.configs.SimpleMailProperties` agrupa endpoint, chave, remetente, modo de desenvolvimento e timeout em um objeto imutável vinculado por `@ConfigurationProperties("shared.email.simplemail")`. `SimpleMailConfiguration` registra esse objeto no Spring. O construtor do adapter recebe somente `WebClient.Builder` e `SimpleMailProperties`, sem vincular propriedades individuais. A validação ocorre ao criar o objeto de configuração, e seu `toString()` oculta todos os valores. Os nomes das variáveis de ambiente e a obrigatoriedade das credenciais permanecem iguais.

A implementação é explicitamente `shared.adapters.email.simplemail.SimpleMailEmailSender`. Ela converte a mensagem para o contrato HTTP do SimpleMail, executa o envio reativo e mantém autenticação, timeout, tradução de falhas e logs no shared. Não depende de `apis.users` nem de qualquer outro módulo de negócio. Um teste de arquitetura impede dependências do shared para `apis`.

`shared.exceptions.EmailDeliveryException` representa falha técnica de envio e não contém corpo de resposta ou causa bruta do provedor. `Mono<Void>` completa quando o provedor aceita a requisição; isso não confirma entrega na caixa de entrada. Os demais módulos não importam a implementação SimpleMail.

As propriedades são `shared.email.simplemail.endpoint`, `api-key`, `sender`, `dev-mode` e `timeout`, configuradas pelas variáveis `SIMPLEMAIL_API_URL`, `SIMPLEMAIL_API_KEY`, `SIMPLEMAIL_SENDER_EMAIL`, `SIMPLEMAIL_DEV_MODE` e `SIMPLEMAIL_TIMEOUT`. Endpoint, chave e remetente continuam obrigatórios, sem valores padrão. Não são gravados em logs ou no repositório. Veja [configuração e comportamento do SimpleMail](users-features.md#simplemail-e-variáveis-de-ambiente).

No módulo de usuários, `VerificationUserEmailSender` implementa a porta específica `UserEmailSender`, monta código/texto/link e delega `EmailMessage` à porta genérica `EmailSender`. A URL pública da verificação permanece sob `users.verification.public-base-url`, fornecida por `USERS_PUBLIC_BASE_URL`. Outros módulos podem enviar suas próprias mensagens sem conhecer o fluxo de verificação.

## Limites desta etapa

- Sem implementações de handlers ou repositórios.
- Sem descoberta, registro ou despacho automático de comandos e queries.
- Sem interfaces extras de agregados ou eventos.
- Exceptions específicas de registro e despacho de handlers ainda não foram especificadas; nenhuma é adicionada nesta etapa.

## Hash de senhas

`shared.passwords.PasswordHasher` fornece hash e verificação reativos pelo adapter `Argon2idPasswordHasher`, com salt por hash e pepper somente por ambiente. `PasswordHashingProperties` centraliza custos e limites de execução. Veja [Hash de senhas com Argon2id](password-hashing.md) para configuração, formato e ciclo de vida do segredo.

## Build

Na raiz, `./mvnw clean verify` ou, no Windows, `.\mvnw.cmd clean verify`, compila e verifica os módulos na ordem das dependências. O projeto requer Java 21.

O build produz a biblioteca `shared` e o JAR executável da aplicação em `application/target/`. A aplicação pode ser iniciada com `java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar` após o build.

A documentação define os contratos acordados. A implementação é entregue em um PR separado.

## Pagination

`shared.pagination.Pagination<T>` representa uma página imutável com `items`, `page` iniciado em zero e `size` solicitado. Copia a lista, exige limites válidos e rejeita mais itens que o tamanho solicitado. Não depende do Spring Data nem expõe uma contagem total de registros.
