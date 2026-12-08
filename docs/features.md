# Fluxo de uma feature

## Responsabilidade

Uma feature representa uma funcionalidade da API e mantém juntos endpoint, request, response, comando, handler e mappers. O handler coordena o caso de uso; agregados e demais componentes do domínio aplicam as regras de negócio.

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
| CommandHandler | Fachada de despacho capaz de encaminhar qualquer implementação registrada de `Command<T>`. |
| Handler da feature | Implementação específica que trata um tipo de comando e coordena o caso de uso. |
| Resultado do comando | Saída do caso de uso, anterior ao mapeamento para o contrato HTTP. |
| Response | Contrato de saída próprio do endpoint. |
| Mappers | Conversões explícitas entre request, comando, resultado e response. |

Aqui, `CommandHandler` nomeia o despachante central descrito na proposta. Ele não contém o tratamento de todos os casos de uso: cada handler específico permanece no pacote da sua feature. A nomenclatura da interface desses handlers será definida na implementação.

O parâmetro `T` representa o resultado lógico de um comando. A assinatura concreta do despacho ainda precisa definir como preservar esse tipo ao retornar `Mono` ou `Flux`. Não se presume que uma única assinatura `Mono<T>` também represente, sem adaptação, um fluxo `Flux<T>`.

Cada comando deve ter exatamente um handler responsável registrado. Comando sem handler ou com registro ambíguo deve resultar em falha explícita de configuração ou despacho, e não em seleção arbitrária de implementação.

## Organização de exemplo

```text
features/
└── openAccount/
    ├── OpenAccountEndpoint
    ├── OpenAccountRequest
    ├── OpenAccountResponse
    ├── OpenAccountCommand
    ├── OpenAccountHandler
    └── OpenAccountMapper
```

Os nomes são ilustrativos. Um resultado de aplicação separado pode ser adicionado quando necessário. A localização das abstrações compartilhadas de comando será definida posteriormente, sem duplicá-las em todas as features.

## Reatividade com WebFlux

O fluxo de execução dos comandos é reativo. Requests, responses e comandos podem ser objetos comuns; a reatividade é expressa pelo pipeline e pelos publishers `Mono` e `Flux`, não pela obrigação de envolver cada campo desses objetos em um publisher.

- `Mono<Response>` representa uma resposta com zero ou um elemento, conforme o contrato da operação.
- `Flux<Response>` representa uma sequência de elementos, conforme o contrato do endpoint.
- `map` converte um valor de forma síncrona, por exemplo resultado em response.
- `flatMap` encadeia uma operação que devolve outro publisher; `flatMapMany` pode transformar um resultado em um fluxo de vários elementos.

O endpoint devolve o publisher ao WebFlux, que gerencia sua assinatura. Não deve chamar `block()` ou `subscribe()` para obter ou enviar a resposta.

O fluxo não deve executar I/O bloqueante nas threads de processamento reativo. A escolha de adaptadores e o tratamento de bibliotecas legadas precisarão preservar essa condição; retornar `Mono` sozinho não torna uma operação bloqueante em não bloqueante.

Referências: [WebFlux](https://docs.spring.io/spring-framework/reference/web/webflux.html) e [Project Reactor](https://projectreactor.io/docs/core/release/reference/).

## Validações e falhas

Validações da request verificam o contrato de entrada. Invariantes, como impedir uma operação inválida sobre um agregado, são responsabilidade do domínio.

O handler usa portas para integrações e não acessa diretamente implementações externas. Falhas percorrem o pipeline reativo até o tratamento de erros da borda HTTP. Status, formato dos erros e política de tradução de exceções serão definidos em uma revisão futura.

## Modelo para novas documentações

Use o [modelo de feature](templates/feature.md) para registrar uma operação. Preencha somente decisões conhecidas e mantenha pendências explícitas. O modelo não substitui o desenho das regras de negócio nem exige implementar todas as seções de uma vez.
