# Arquitetura inicial

## Objetivo

O SimuBank representa um sistema bancário simulado, mas funcional. A organização do código deve permitir desenvolver operações bancárias com regras de negócio explícitas, integrações substituíveis e funcionalidades localizadas em seus próprios pacotes.

Esta é uma primeira proposta para revisão. Não define ainda banco de dados, provedor de pagamento, broker ou estratégia de implantação.

## Estrutura de desenvolvimento

| Abordagem | Papel no projeto |
| --- | --- |
| DDD | Modelar o negócio com agregados, entidades, objetos de valor, portas e exceções de domínio. |
| Ports and Adapters | Expressar necessidades de integração em portas e implementá-las em adaptadores. |
| Vertical Slice | Reunir endpoint, request, response, comando, handler e mappers de uma funcionalidade no pacote da feature. |
| Command Pattern | Representar uma intenção em um comando e encaminhá-lo ao handler responsável. |

## Organização proposta

`apis/` representa uma organização lógica de pacotes. A tradução para diretórios Maven e submódulos físicos será definida em uma etapa posterior.

```text
apis/
└── apiExample/
    ├── features/
    │   └── featureExample/
    │       ├── FeatureExampleEndpoint
    │       ├── FeatureExampleRequest
    │       ├── FeatureExampleResponse
    │       ├── FeatureExampleCommand
    │       ├── FeatureExampleHandler
    │       └── FeatureExampleMapper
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

Os nomes internos ilustram responsabilidades. Não exigem uma classe ou pasta sem uso, nem determinam ainda a localização do mecanismo compartilhado de comandos.

## Features

Cada feature concentra a implementação de um caso de uso: seu endpoint, seus contratos de entrada e saída, comando, handler e mappers. Os contratos HTTP são próprios de cada operação; entidades de domínio não devem ser expostas como request ou response.

O endpoint traduz a entrada em comando e o envia ao `CommandHandler`, responsável pelo despacho. O handler específico da feature coordena o caso de uso, recorrendo ao domínio e às portas necessárias. As regras de negócio permanecem no domínio.

O detalhamento está em [Fluxo de uma feature](features.md).

## Domain

O domínio contém agregados, respectivas raízes, entidades quando necessárias, objetos de valor, exceções e abstrações relacionadas ao negócio. A raiz do agregado protege suas invariantes e controla alterações nas entidades que pertencem ao agregado.

As portas expressam necessidades do negócio, como persistência de contas, consulta de usuários e processamento de pagamentos. Seus contratos ficam em `domain/ports`; detalhes de banco de dados, protocolo HTTP e fornecedor pertencem aos adaptadores.

Uma abstração deve representar uma necessidade concreta. Não é necessário criar interfaces para todas as classes.

### Módulos por raiz de agregado

A diretriz inicial deste projeto é organizar um módulo de negócio por raiz de agregado, por exemplo usuário, conta ou pagamento. Essa é uma escolha do projeto para avaliação, não uma exigência universal de DDD.

Cada módulo é dono de seu modelo e de suas regras. Um módulo não acessa diretamente repositórios, entidades internas ou adaptadores de outro. A interação ocorre por contratos públicos explícitos e eventos.

A proposta é usar **Spring Modulith** para organizar e verificar limites dos módulos e apoiar a comunicação por eventos. Módulos lógicos do Modulith não são automaticamente submódulos Maven: essa divisão física ainda será definida.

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
    Endpoint[Endpoint da feature] --> Dispatcher[CommandHandler: despacho]
    Dispatcher --> Handler[Handler da feature]
    Handler --> Domain[Domínio e portas]
    Adapter[Adaptadores] -. implementam .-> Domain
    Background[Background] --> Dispatcher
    Configs[Configs] -. conecta implementações .-> Adapter
```

Features coordenam os casos de uso. O domínio define as regras e os contratos de integração. Adaptadores implementam esses contratos, e configurações conectam as implementações à aplicação.

## Pontos para as próximas revisões

- Divisão física em submódulos Maven e correspondência com os módulos de negócio.
- Localização, registro e validação dos handlers do mecanismo de comandos.
- Contratos públicos e eventos entre módulos.
- Convenção definitiva para `background/`.
- Transações reativas, persistência, eventos, falhas e observabilidade.
