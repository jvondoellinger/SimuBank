# Arquitetura inicial

**Português (Brasil)** | [English (US)](en-us/architecture.md)

## Objetivo

O SimuBank representa um sistema bancário simulado, mas funcional. A organização do código deve permitir desenvolver operações bancárias com regras de negócio explícitas, integrações substituíveis e funcionalidades localizadas em seus próprios pacotes.

Esta arquitetura evolui em etapas. O módulo de usuários utiliza PostgreSQL com Spring Data R2DBC e logs SLF4J + Log4j2, conforme [Persistência e logs de usuários](users-persistence.md). As escolhas de hospedagem, banco em nuvem, cache, SMTP, observabilidade, mensageria, orquestração, agendamento e autenticação estão registradas em [Provedores e arquitetura de nuvem](cloud-platform.md). A implantação e as integrações serão implementadas em etapas.

## Estrutura de desenvolvimento

| Abordagem | Papel no projeto |
| --- | --- |
| DDD | Modelar o negócio com agregados, entidades, objetos de valor, portas e exceções de domínio. |
| Ports and Adapters | Expressar necessidades de integração em portas e implementá-las em adaptadores. |
| Vertical Slice | Reunir endpoint, request, response, comando, handler e mappers de uma funcionalidade no pacote da feature. |
| Command Pattern | Representar uma intenção em um comando e encaminhá-lo ao handler responsável. |

Comandos representam intenções de alteração; queries representam consultas sem alteração do estado de negócio. Ambos têm contratos e handlers próprios. Essa separação não exige, nesta etapa, bancos diferentes para leitura e escrita.

## Formatação Java

Use tabulações com largura visual de quatro colunas. Separe validações, preparação dos dados e retorno com linhas em branco quando forem etapas distintas. Em cadeias reativas longas, alinhe os operadores verticalmente.

Com **quatro ou mais argumentos**, quebre a linha depois de `(`, escreva um argumento por linha e alinhe o fechamento com o início da chamada. A mesma regra vale para parâmetros de métodos e construtores. Até três itens podem ficar na mesma linha. Declare os componentes de um `record` verticalmente.

```java
return new PaymentIntent(
    id,
    method,
    amount,
    expectedSuccess
);
```

Todo `if` usa chaves. Abra o bloco na linha da condição e deixe o corpo e o fechamento em linhas separadas. Nas consultas SQL em Java e nos arquivos `.sql`, inicie cada cláusula em uma nova linha e use palavras-chave em maiúsculas.

```java
if (active) {
    refresh();
}
```

```sql
SELECT *
FROM simubank.clients
WHERE id = :id
```

O job `verify` verifica a formatação em cada PR antes dos testes. O script adiciona chaves e quebra listas longas. Corrija o SQL manualmente. A verificação cobre consultas e comandos de manipulação de dados. Preserve os checksums das migrações Flyway já aplicadas.

Na raiz do projeto, com JDK 21, execute o script antes do formatador. Ele usa o parser Java para contar argumentos por chamada, inclusive nas chamadas aninhadas. O [perfil Eclipse JDT](../.mvn/java-formatter.xml) aplica a indentação e preserva as quebras, com largura de referência de 120 colunas.

```powershell
java scripts/BackendStyle.java
.\mvnw.cmd formatter:format
```

Para verificar sem alterar arquivos, execute os comandos abaixo. No Linux e no macOS, substitua `.\mvnw.cmd` por `./mvnw`.

```powershell
java scripts/BackendStyle.java --check
.\mvnw.cmd formatter:validate "-Dformatter.cache.skip=true"
```

## Organização proposta

O build é organizado em um POM agregador na raiz, um módulo Maven `shared` para contratos comuns, os módulos de negócio `apis/users` e `apis/authentication`, e a aplicação Spring Boot em `application`. A aplicação depende dos três módulos. Cada módulo de negócio depende apenas de shared entre os módulos do SimuBank, e shared não possui dependências internas.

`apis/` organiza os módulos de negócio em diretórios e pacotes. `apis/users` contém o agregado de identidade de usuário e `apis/authentication` controla tokens e sessões. A estrutura interna proposta para um módulo é:

```text
apis/
└── apiExample/
    ├── application/
    │   ├── dispatch/
    │   ├── exceptionhandlers/
    │   ├── models/
    │   └── features/
    │       └── featureExample/
    │           ├── FeatureExampleEndpoint
    │           ├── FeatureExampleRequest
    │           ├── FeatureExampleResponse
    │           ├── FeatureExampleCommand
    │           ├── FeatureExampleHandler
    │           └── FeatureExampleMapper
    ├── domain/
    │   ├── aggregates/
    │   ├── entities/       # quando necessárias
    │   ├── valueobjects/   # quando necessários
    │   ├── ports/
    │   ├── events/
    │   └── exceptions/
    ├── adapters/
    ├── background/         # proposta em avaliação
    └── configs/
```

Os nomes internos ilustram responsabilidades. Não exigem uma classe ou pasta sem uso. As interfaces compartilhadas ficam em `com.jvond.simubank.shared`, organizadas nos pacotes `commands`, `queries` e `repositories`. O mecanismo de registro e despacho ainda não é implementado nesta etapa.

O pacote `application` de cada módulo contém `features`, `models`, `dispatch` e `exceptionhandlers` como irmãos. Ele coordena os casos de uso e seus DTOs; o domínio permanece independente. Esse pacote é diferente do módulo Maven `application`, que inicializa o Spring Boot.

## Shared

O módulo `shared` reúne somente os contratos comuns definidos até aqui: `Command<T>`, `CommandHandler<T>`, `Query<T>`, `QueryHandler<T>` e `BaseRepository<T, Id>`.

Os contratos reativos dependem do Reactor Core, sem depender de Spring WebFlux, Spring Data ou adaptadores concretos. Os domínios podem especializar `BaseRepository` em suas portas, sem expor detalhes do banco de dados.

As exceptions compartilhadas definidas são `RepositoryReadException`, `RepositoryWriteException`, `CommandExecutionException` e `QueryExecutionException`, no pacote `shared.exceptions`. Elas representam falhas, propagadas pelo fluxo reativo; ausência de resultado não é erro de repositório ou query. Não são criadas outras exceptions ou interfaces por antecipação. Veja as assinaturas e suas responsabilidades em [Contratos do shared](shared.md).

## Features

Cada feature concentra a implementação de um caso de uso: seu endpoint, seus contratos de entrada e saída, comando ou query, handler e mappers. Os contratos HTTP são próprios de cada operação; entidades de domínio não devem ser expostas como request ou response.

O endpoint traduz a entrada em comando ou query e aciona o contrato correspondente: `CommandHandler<T>` ou `QueryHandler<T>`. A implementação futura do despacho encaminhará a operação ao handler específico da feature, que coordena o caso de uso recorrendo ao domínio e às portas necessárias. As regras de negócio permanecem no domínio.

O detalhamento está em [Fluxo de uma feature](features.md).

## Domain

O domínio contém agregados, respectivas raízes, entidades quando necessárias, objetos de valor, exceções e abstrações relacionadas ao negócio. A raiz do agregado protege suas invariantes e controla alterações nas entidades que pertencem ao agregado.

As portas expressam necessidades do negócio, como persistência de contas, consulta de usuários e processamento de pagamentos. Seus contratos ficam em `domain/ports`; detalhes de banco de dados, protocolo HTTP e fornecedor pertencem aos adaptadores.

Uma abstração deve representar uma necessidade concreta. Não é necessário criar interfaces para todas as classes.

Testes de arquitetura impedem que cada domínio dependa de outras camadas ou do domínio interno de outro módulo. As exceções permitidas são o módulo `shared`, tipos Java (incluindo `Optional`) e bibliotecas reativas. Veja [Limites de dependências do domínio](domain-boundaries.md) para o escopo e a execução da regra.

### Módulos por raiz de agregado

A diretriz inicial deste projeto é organizar um módulo de negócio por raiz de agregado, por exemplo usuário, conta ou pagamento. Essa é uma escolha do projeto para avaliação, não uma exigência universal de DDD.

O primeiro módulo, `users`, representa a identidade de acesso, separada do cliente bancário. Seu ciclo de vida e a exclusão agendada com prazo de 30 dias estão descritos em [Core do módulo de usuários](users.md).

Cada módulo é dono de seu modelo e de suas regras. Nenhum módulo de negócio depende de qualquer outro módulo de negócio, em nenhuma camada. Toda integração usa contratos ou eventos do shared. A aplicação reúne os módulos por injeção de dependência.

**Spring Modulith** verifica os módulos lógicos Users, Authentication e Shared, declarados explicitamente. Maven Enforcer e ArchUnit impedem dependências diretas entre módulos de negócio. `shared` é um módulo Maven de contratos; ele não representa um agregado ou uma funcionalidade de negócio.

Eventos publicados entre módulos precisam de contratos próprios. Publicar um evento não significa, por si só, entrega durável ou processamento garantido. Persistência de eventos, transações, reprocessamento, idempotência e tratamento de falhas serão detalhados posteriormente, considerando o fluxo reativo.

Referências: [Spring Modulith](https://spring.io/projects/spring-modulith/), [fundamentos de módulos](https://docs.spring.io/spring-modulith/reference/fundamentals.html) e [eventos](https://docs.spring.io/spring-modulith/reference/events.html).

## Adapters

`adapters/` contém implementações das portas: acesso a bancos de dados, provedores de pagamento, serviços externos e outras integrações.

O adaptador converte modelos externos para os contratos internos e traduz falhas técnicas quando necessário. O domínio não depende dessas implementações.

Logging técnico pode usar a infraestrutura da aplicação diretamente. Quando o negócio precisar de um registro com significado próprio, como auditoria de uma operação, essa necessidade pode ser expressa em uma porta e implementada por um adaptador. Não é obrigatório transformar todo log técnico em uma porta de domínio.

## Background — proposta em avaliação

A proposta é reservar `background/` para pontos de entrada que executam fora de uma requisição HTTP: tarefas agendadas, consumidores de mensagens e listeners de eventos.

Esses componentes traduzem o estímulo recebido e acionam um caso de uso, podendo despachar um comando. As regras de negócio continuam no domínio.

Para evitar sobreposição com `adapters/`, a convenção proposta é:

- `background/`: ponto de entrada e coordenação da execução em segundo plano.
- `adapters/`: implementação de portas e detalhes de integração com sistemas externos, incluindo publicação em brokers quando houver uma porta para isso.

Um consumidor também é conceitualmente um adaptador de entrada. O pacote `background/` é uma escolha organizacional para tornar esses pontos de entrada visíveis. Ainda será avaliado se listeners do Modulith e consumidores de brokers devem compartilhar esse pacote.

## Configs

`configs/` reúne configurações do módulo que se aplicam a mais de um pacote: composição de beans, escopos customizados, configuração de integrações e proxies de cache, por exemplo.

Uma configuração exclusiva de uma feature ou de um adaptador pode permanecer próxima de quem a utiliza. `configs/` não concentra regras de negócio nem serve como pacote genérico de utilitários.

## Direção das dependências

```mermaid
flowchart LR
    Endpoint[Endpoint da feature] --> Dispatcher[CommandHandler ou QueryHandler: despacho futuro]
    Dispatcher --> Handler[Handler da feature]
    Handler --> Domain[Domínio e portas]
    Adapter[Adaptadores] -. implementam .-> Domain
    Background[Background] --> Dispatcher
    Configs[Configs] -. conecta implementações .-> Adapter
    Handler --> Shared[Contratos do shared]
    Domain --> Shared
```

Features coordenam os casos de uso. O domínio define as regras e os contratos de integração. Adaptadores implementam esses contratos, e configurações conectam as implementações à aplicação.

## Pontos para as próximas revisões

- Divisão física dos módulos de negócio e correspondência com os agregados.
- Implementação, registro e validação dos handlers de comandos e queries.
- Suporte a queries com múltiplos resultados nos handlers; nesta etapa o retorno é `Mono<T>`.
- Definição futura de exceptions específicas de registro e despacho, se necessárias.
- Contratos públicos e eventos entre módulos.
- Convenção definitiva para `background/`.
- Transações reativas, persistência, eventos, falhas e observabilidade.

## Repositórios reativos

Em `accounts`, `clients`, `payments` e `statements`, o adaptador implementa a porta de domínio e converte os registros de persistência. As interfaces `R2dbc*Repository` concentram as consultas em `adapters/persistence/r2dbc`. Os adaptadores `R2dbc*Adapter` e os registros de persistência ficam no mesmo pacote. Na aplicação, os repositórios ficam em `events/r2dbc` e `identity/r2dbc`. Prefira os métodos herdados ou derivados do Spring Data R2DBC para buscar, contar, verificar existência e remover. Para inserir um cliente com UUID atribuído pela aplicação, `R2dbcEntityTemplate.insert` gera o INSERT sem interpretar a chave como entidade existente.

Use `@Query` para joins, operações condicionais, JSONB, paginação com ordenação explícita e bloqueios. Use `@Modifying` quando a escrita só precisar da contagem ou conclusão. Com `RETURNING`, mapeie as linhas retornadas. A outbox segue a mesma separação. O bloqueio consultivo de ciclo de vida usa `DatabaseClient` em um repositório específico porque não representa uma entidade.

Os repositórios participam da transação reativa do caso de uso. As regras de negócio não dependem do Spring Data. JPA e JDBC bloqueiam a thread de chamada e não participam automaticamente da transação R2DBC. O Flyway continua usando JDBC na inicialização.
