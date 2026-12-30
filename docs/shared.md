# Contratos do módulo shared

**Português (Brasil)** | [English (US)](en-us/shared.md)

## Responsabilidade e dependências

`shared` é um módulo Maven de contratos comuns. A aplicação Spring Boot fica em `application` e depende de `shared`. Os contratos usam Java e Reactor. O módulo também inclui o adapter reutilizável SendPulse SMTP, com Spring Mail e SLF4J, além do hash de senhas Argon2id com Spring Security Crypto e Bouncy Castle. Os contratos permanecem separados da implementação do provedor, e o shared não depende de módulos de negócio.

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

`shared.email.EmailSender.send(EmailMessage)` retorna `Mono<Void>`. `EmailMessage` exige destinatário, assunto e corpo, com URLs opcionais de aplicação e ação. Seu conteúdo é independente do provedor, e sua representação textual é ocultada.

`shared.adapters.email.sendpulse.SendPulseEmailSender` implementa a porta com Spring Mail/Jakarta Mail e SMTP autenticado. `SendPulseProperties` reúne as configurações validadas em um objeto imutável e com representação ocultada; `SendPulseConfiguration` registra esse objeto, configura TLS e timeouts e cria um scheduler limitado para e-mail. O SMTP bloqueante executa fora das threads do event loop. Os demais módulos não importam a implementação do provedor, e os testes de arquitetura preservam a independência do shared em relação aos módulos de negócio.

`EmailDeliveryException` representa falha técnica sanitizada, sem detalhes ou causa bruta do SMTP. A conclusão significa aceitação pelo servidor, não entrega na caixa de entrada. `VerificationUserEmailSender` compõe código, texto e link do caso de uso antes de delegar à porta compartilhada. A URL pública da verificação continua usando `USERS_PUBLIC_BASE_URL`.

Veja [configuração e comportamento do SendPulse](sendpulse.md) para variáveis obrigatórias, TLS, workers, cancelamento e testes. A implementação substitui o SimpleMail; sua configuração e o adapter HTTP foram removidos.

## Limites desta etapa

- Sem implementações de handlers ou repositórios.
- Sem descoberta, registro ou despacho automático de comandos e queries.
- Sem interfaces extras de agregados ou eventos.
- Exceptions específicas de registro e despacho de handlers ainda não foram especificadas; nenhuma é adicionada nesta etapa.

## Hash de senhas

`shared.passwords.PasswordHasher` fornece hash e verificação reativos pelo adapter `Argon2idPasswordHasher`, com salt por hash e pepper somente por ambiente. `PasswordHashingProperties` centraliza custos e limites de execução. Veja [Hash de senhas com Argon2id](password-hashing.md) para configuração, formato e ciclo de vida do segredo.

## Moeda e tipos de pagamento

`Money` armazena unidades menores e uma `java.util.Currency`. Para valores do SimuBank em centavos, use `Money.brl(1250)`. Passe `Money.BRL` às respostas HTTP. O JSON continua expondo `"currency":"BRL"`. O adaptador da Stripe envia o código em minúsculas e a entrada converte o código recebido em `Currency` antes da comparação.

`shared.payments` define os contratos de valor usados por agendamentos, pagamentos e extratos. `PaymentMethod` inclui `INTERNAL_TRANSFER`. `PaymentDirection` representa o sentido do lançamento. `PaymentStatus` identifica o estado informado no evento e no histórico. As colunas de texto e os eventos v1 mantêm os nomes dos enums. Ao incluir uma modalidade ou estado no domínio de pagamentos, atualize também o contrato compartilhado e o mapeamento de agendamentos. O teste `PaymentContractMappingTest` verifica a cobertura.

`ActualPaymentMethod` guarda o código efetivamente confirmado pelo provedor. O Checkout dinâmico pode devolver um código diferente dos métodos solicitáveis. Os adaptadores convertem esse valor para texto ao persistir, publicar o evento ou gerar a resposta HTTP, preservando `null` até a confirmação.

## Build

Na raiz, `./mvnw clean verify` ou, no Windows, `.\mvnw.cmd clean verify`, compila e verifica os módulos na ordem das dependências. O projeto requer Java 21.

O build produz a biblioteca `shared` e o JAR executável da aplicação em `application/target/`. A aplicação pode ser iniciada com `java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar` após o build.

A documentação define os contratos acordados. A implementação é entregue em um PR separado.

## Pagination

`shared.pagination.Pagination<T>` representa uma página imutável com `items`, `page` iniciado em zero e `size` solicitado. Copia a lista, exige limites válidos e rejeita mais itens que o tamanho solicitado. Não depende do Spring Data nem expõe uma contagem total de registros.
