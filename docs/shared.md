# Contratos do módulo shared

## Responsabilidade e dependências

`shared` é um módulo Maven de contratos comuns. A aplicação Spring Boot fica em `application` e depende de `shared`. O módulo compartilhado depende apenas do Reactor Core para os tipos reativos; não inclui implementações, beans Spring ou integrações de persistência.

Esta etapa contém somente cinco interfaces, na ordem definida: `Command<T>`, `CommandHandler<T>`, `Query<T>`, `QueryHandler<T>` e `BaseRepository<T, Id>`.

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

## Limites desta etapa

- Sem implementações de handlers ou repositórios.
- Sem descoberta, registro ou despacho automático de comandos e queries.
- Sem interfaces extras de agregados, eventos ou serviços.
- Exceptions compartilhadas foram mencionadas, mas seus nomes, hierarquia e contratos ainda precisam ser ditados. Nenhuma é adicionada antecipadamente.

## Build

Na raiz, `./mvnw clean verify` ou, no Windows, `.\mvnw.cmd clean verify`, compila e verifica os módulos na ordem das dependências. O projeto requer Java 21.

O build produz a biblioteca `shared` e o JAR executável da aplicação em `application/target/`. A aplicação pode ser iniciada com `java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar` após o build.

A documentação define os contratos acordados. A implementação é entregue em um PR separado.
