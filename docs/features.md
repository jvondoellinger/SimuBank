# Fluxo de uma feature

**Português (Brasil)** | [English (US)](en-us/features.md)

## Responsabilidade

Uma feature representa uma funcionalidade da API e mantém juntos endpoint, request, response, comando ou query, handler e mappers. O handler coordena o caso de uso; agregados e demais componentes do domínio aplicam as regras de negócio.

## Fluxo HTTP e comandos

```mermaid
sequenceDiagram
    participant Client as Cliente HTTP
    participant Endpoint as Endpoint da feature
    participant Mapper as Mappers da feature
    participant Dispatcher as CommandHandler (despacho)
    participant Handler as Handler específico
    participant Domain as Domínio e portas
    Client->>Endpoint: Request da operação
    Endpoint->>Mapper: Converter request em comando
    Mapper-->>Endpoint: Command<T>
    Endpoint->>Dispatcher: Despachar comando
    Dispatcher->>Handler: Encaminhar pelo tipo do comando
    Handler->>Domain: Aplicar regras e acessar portas
    Domain-->>Handler: Resultado
    Handler-->>Dispatcher: Publisher do resultado
    Dispatcher-->>Endpoint: Publisher do resultado
    Endpoint->>Mapper: map/flatMap para response
    Endpoint-->>Client: Mono<Response> ou Flux<Response>
```

O diagrama mostra o encadeamento lógico. Em Reactor, o trabalho reativo ocorre mediante assinatura; o despacho não deve realizar uma assinatura manual para executar o comando.

## Contratos e nomes

| Elemento | Responsabilidade |
| --- | --- |
| Request | Contrato de entrada próprio do endpoint, com validações de formato. |
| Command<T> | Intenção a executar e associação ao tipo de resultado `T`, sem detalhes HTTP. |
| CommandHandler<T> | Contrato `Mono<T> handle(Command<T> command)`; a implementação do despacho será definida depois. |
| Query<T> | Consulta associada ao tipo de resultado `T`, sem alteração do estado de negócio. |
| QueryHandler<T> | Contrato `Mono<T> handle(Query<T> query)`; a implementação do despacho será definida depois. |
| Handler da feature | Implementação específica que trata um tipo de comando e coordena o caso de uso. |
| Resultado do comando ou query | Saída do caso de uso, anterior ao mapeamento para o contrato HTTP. |
| Response | Contrato de saída próprio do endpoint. |
| Mappers | Conversões explícitas entre request, comando, resultado e response. |

As interfaces `CommandHandler<T>` e `QueryHandler<T>` ficam no módulo `shared`. A proposta mantém o despacho para handlers específicos dentro das features. As interfaces definem a entrada e a saída dessa operação, mas não implementam descoberta, registro ou roteamento. Nenhum contrato adicional de despacho é introduzido nesta etapa.

O parâmetro `T` representa o resultado lógico de um comando ou query. Os handlers retornam `Mono<T>`, conforme a decisão inicial. Suporte direto a `Flux<T>` nos handlers será definido depois; não se deve tratar `Mono<T>` como equivalente a um fluxo com vários resultados.

Na implementação futura do registro, cada comando ou query deve ter exatamente um handler responsável. Operação sem handler ou com registro ambíguo deve resultar em falha explícita de configuração ou despacho, e não em seleção arbitrária de implementação. Os tipos de exceptions para essas situações ainda não foram definidos.

## Queries

Uma query representa uma consulta e não altera o estado de negócio. O fluxo mantém os contratos próprios do endpoint:

```text
Request → mapper → Query<T> → QueryHandler<T>
        → handler específico da feature → domínio/portas
        → Mono<T> → map para Response → Mono<Response>
```

O endpoint não transforma uma consulta em comando apenas para reutilizar o fluxo de escrita. Request e response continuam sendo próprios da operação, e os mappers permanecem no pacote da feature.

## Organização de exemplo

```text
application/features/
└── openAccount/
    ├── OpenAccountEndpoint
    ├── OpenAccountRequest
    ├── OpenAccountResponse
    ├── OpenAccountCommand
    ├── OpenAccountHandler
    └── OpenAccountMapper
```

Os nomes são ilustrativos. Uma feature de consulta terá sua própria implementação de `Query<T>` no lugar do comando. Um resultado de aplicação separado pode ser adicionado quando necessário. As abstrações comuns ficam no módulo `shared`, sem duplicá-las em todas as features.

## Reatividade com WebFlux

O fluxo de execução dos comandos e queries é reativo. Requests, responses, comandos e queries podem ser objetos comuns; a reatividade é expressa pelo pipeline e pelos publishers `Mono` e `Flux`, não pela obrigação de envolver cada campo desses objetos em um publisher.

- `Mono<Response>` representa uma resposta com zero ou um elemento, conforme o contrato da operação.
- `Flux<Response>` representa uma sequência de elementos, conforme o contrato do endpoint.
- `map` converte um valor de forma síncrona, por exemplo resultado em response.
- `flatMap` encadeia uma operação que devolve outro publisher; `flatMapMany` pode transformar um resultado em um fluxo de vários elementos.

Os contratos atuais de handler oferecem apenas `Mono<T>`. `Flux<T>` já é usado por `BaseRepository.findAll()`, mas não há ainda um contrato de handler para consultas em fluxo. O trecho sobre `Flux<Response>` descreve a capacidade do WebFlux, não uma assinatura já disponível nos handlers.

O endpoint devolve o publisher ao WebFlux, que gerencia sua assinatura. Não deve chamar `block()` ou `subscribe()` para obter ou enviar a resposta.

O fluxo não deve executar I/O bloqueante nas threads de processamento reativo. A escolha de adaptadores e o tratamento de bibliotecas legadas precisarão preservar essa condição; retornar `Mono` sozinho não torna uma operação bloqueante em não bloqueante.

Referências: [WebFlux](https://docs.spring.io/spring-framework/reference/web/webflux.html) e [Project Reactor](https://projectreactor.io/docs/core/release/reference/).

## Validações e falhas

Validações da request verificam o contrato de entrada. Invariantes, como impedir uma operação inválida sobre um agregado, são responsabilidade do domínio.

O handler usa portas para integrações e não acessa diretamente implementações externas. Falhas percorrem o pipeline reativo até o tratamento de erros da borda HTTP. Status, formato dos erros e política de tradução de exceções serão definidos em uma revisão futura.

O shared já define `RepositoryReadException` para falhas técnicas de leitura, `RepositoryWriteException` para gravação ou exclusão, `CommandExecutionException` para falhas próprias da execução de comandos e `QueryExecutionException` para falhas próprias da execução de queries. A causa original deve ser preservada ao traduzir uma falha. Erros de portas e exceções de domínio podem manter seu tipo ao atravessar o handler.

Não encontrar dados não é erro de query nem de repositório: uma consulta sem resultado completa vazia. Essa ausência não deve ser convertida em exception por `switchIfEmpty(Mono.error(...))`. A representação HTTP de uma resposta vazia ainda será definida por operação.

## Modelo para novas documentações

Use o [modelo de feature](templates/feature.md) para registrar uma operação. Preencha somente decisões conhecidas e mantenha pendências explícitas. O modelo não substitui o desenho das regras de negócio nem exige implementar todas as seções de uma vez.
