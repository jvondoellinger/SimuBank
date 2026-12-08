# Convenções de idioma

**Português (Brasil)** | [English (US)](en-us/language-conventions.md)

## Padrão do projeto

A aplicação SimuBank será desenvolvida em **inglês americano (`en-US`)**. Os termos, a grafia e as convenções de nomenclatura devem seguir esse padrão de forma consistente.

| Elemento | Idioma |
| --- | --- |
| Código: classes, interfaces, métodos, atributos, variáveis e constantes | Inglês americano (`en-US`) |
| Pastas, pacotes, módulos e arquivos de código | Inglês americano (`en-US`) |
| Contratos da API: rotas, campos de request/response e códigos de erro | Inglês americano (`en-US`) |
| Textos da aplicação: interface, mensagens de erro, validação e logs | Inglês americano (`en-US`) |
| Comentários comuns no código (`//` e `/* ... */`) | Inglês americano (`en-US`) |
| Javadoc (`/** ... */`), incluindo descrições das tags | Inglês americano (`en-US`) e português brasileiro (`pt-BR`) no mesmo bloco |
| Nomes de branches | Inglês americano (`en-US`) |
| Mensagens de commit, incluindo título e corpo | Inglês americano (`en-US`) |
| Títulos e descrições dos pull requests | Português brasileiro (`pt-BR`) |
| Documentação e templates de documentação | Versões equivalentes em `pt-BR` e `en-US` |

Toda documentação deve ter uma versão em português brasileiro e outra em inglês americano, com o mesmo conteúdo e links para alternar entre elas. Os documentos em português permanecem em `docs/`; as versões em inglês ficam em `docs/en-us/`. O README possui as versões `README.md` e `README.en-US.md`. Templates também seguem esse padrão. Ao alterar uma regra, contrato ou exemplo, atualize ambas as versões no mesmo PR de documentação.

As discussões de revisão podem continuar em português brasileiro. Nomes de arquivos e pastas da documentação seguem o padrão em inglês, como `docs/language-conventions.md`.

## Terminologia e nomes

Use termos de negócio em inglês de forma consistente: `account`, `customer`, `payment`, `transfer`, `deposit`, `withdrawal` e `balance`, por exemplo. Não misture traduções para o mesmo conceito em código, contratos e pastas.

Use grafia americana, como `authorization` e `behavior`. Respeite as convenções da linguagem e da ferramenta: pacotes Java em minúsculas, tipos em `PascalCase`, métodos e atributos em `camelCase` e constantes em `UPPER_SNAKE_CASE`.

Exemplos de nomes: `OpenAccountCommand`, `FindAccountQuery`, `RepositoryReadException` e `shared`. Os nomes técnicos existentes, como `Command`, `Query`, `features`, `domain`, `adapters` e `configs`, seguem em inglês.

## Commits e pull requests

Escreva o conteúdo dos commits em inglês, inclusive o escopo quando houver. Exemplos:

```text
feat(shared): add repository exceptions
docs: define language conventions
fix(accounts): prevent withdrawals with insufficient funds
```

Os exemplos usam o formato já adotado no repositório. A regra de idioma se aplica também aos commits gerados durante squash, merge ou revert: revise a mensagem para mantê-la em inglês, mesmo quando o título do PR estiver em português.

Os PRs devem apresentar o problema, a alteração e a validação em português brasileiro. Identificadores do código permanecem em sua forma original, por exemplo:

```text
Título do PR: feat: adiciona exceptions de repositório ao shared
Validação: Executado clean verify com Java 21, sem falhas.
```

## Javadoc bilíngue

Cada bloco Javadoc deve apresentar primeiro a descrição em en-US e depois a versão equivalente em pt-BR, identificando os idiomas. As descrições de `@param`, `@return` e `@throws`, quando presentes, também devem conter ambos os idiomas na mesma tag, sem duplicar a tag para o mesmo parâmetro. Nomes de tipos, métodos, parâmetros e referências `{@link ...}` permanecem em inglês.

```java
/**
 * <p><strong>en-US:</strong> Executes the command reactively.</p>
 *
 * <p><strong>pt-BR:</strong> Executa o comando de forma reativa.</p>
 *
 * @param command en-US: command to execute; pt-BR: comando a executar
 * @return en-US: reactive result; pt-BR: resultado reativo
 */
```

Use HTML compatível com Javadoc para separar os idiomas; não dependa da renderização de Markdown. Ao revisar o contrato, atualize os dois textos juntos. Esta regra não altera a convenção en-US para identificadores, mensagens da aplicação, comentários comuns e commits.

## Aplicação da convenção

A regra vale para novas alterações. Textos e comentários existentes em português serão alinhados quando os respectivos trechos forem revisados, sem exigir renomeações ou uma tradução em massa nesta alteração de documentação.
