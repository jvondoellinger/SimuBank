# [Nome da feature]

**Português (Brasil)** | [English (US)](../en-us/templates/feature.md)

> Modelo inicial para preenchimento progressivo. Remova as instruções ao documentar uma feature real. Marque decisões ainda não tomadas como «A definir».

## Objetivo

[Qual necessidade do negócio esta feature atende?]

## Módulo e agregado

- Módulo proprietário: [nome].
- Raiz de agregado: [nome].
- Pacote da feature: `apis/[apiExample]/application/features/[featureExample]`.

## Entrada HTTP

- Método e rota: [a definir].
- Request própria: [nome e campos].
- Validações de entrada: [formato, obrigatoriedade e limites].

## Comando ou query e despacho

- Tipo da operação: [comando para alteração ou query para consulta].
- Contrato: [implementação de `Command<T>` ou `Query<T>`].
- Resultado lógico `T`: [tipo].
- Retorno do handler: `Mono<T>`; suporte direto a `Flux<T>` ainda será definido.
- Handler específico: [classe dentro da feature].
- Contrato do handler: [`CommandHandler<T>` ou `QueryHandler<T>`].
- Registro e despacho: [como localizar o handler específico; implementação ainda a definir].

## Fluxo do caso de uso

1. Receber e validar a request.
2. Mapear a request para o comando ou query.
3. Acionar `CommandHandler<T>` ou `QueryHandler<T>`, conforme a operação.
4. Executar o handler específico, aplicando as regras do domínio e usando portas.
5. Mapear o resultado para a response dentro do pipeline reativo.
6. Devolver o publisher ao WebFlux.

[Detalhar as etapas específicas desta operação.]

## Regras de domínio

[Descrever invariantes, pré-condições, mudanças de estado e exceções de negócio. Identificar o agregado responsável.]

## Portas e adaptadores

| Necessidade | Porta no domínio | Adaptador responsável |
| --- | --- | --- |
| [necessidade] | [contrato] | [implementação ou a definir] |

## Saída HTTP

- Response própria: [nome e campos].
- Status de sucesso: [a definir].
- Comportamento sem resultado: [a definir].
- Erros e tradução HTTP: [a definir].
- Mappers: [request → comando/query; resultado → response].

## Eventos e background

[Se houver, registrar eventos publicados ou consumidos, contratos entre módulos e pontos de entrada em segundo plano. Indicar quando não se aplica.]

## Configurações

[Configurações exclusivas da feature e configurações de módulo em `configs/`, se houver.]

## Critérios de aceitação

- [Resultado observável do cenário de sucesso].
- [Comportamento quando uma regra de negócio é violada].
- [Comportamento relevante diante de falha de integração].

## Pendências para revisão

[Registrar decisões em aberto, inclusive transações, idempotência e entrega de eventos quando aplicáveis.]
