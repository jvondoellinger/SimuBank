# Language conventions

[Português (Brasil)](../language-conventions.md) | **English (US)**

## Project standard

The SimuBank application will be developed in **American English (`en-US`)**. Terminology, spelling, and naming conventions must consistently follow this standard.

| Element | Language |
| --- | --- |
| Code: classes, interfaces, methods, fields, variables, and constants | American English (`en-US`) |
| Directories, packages, modules, and source files | American English (`en-US`) |
| API contracts: routes, request/response fields, and error codes | American English (`en-US`) |
| Application text: UI, error messages, validation, and logs | American English (`en-US`) |
| Ordinary code comments (`//` and `/* ... */`) | American English (`en-US`) |
| Javadoc (`/** ... */`), including tag descriptions | American English (`en-US`) and Brazilian Portuguese (`pt-BR`) in the same block |
| Branch names | American English (`en-US`) |
| Commit messages, including subject and body | American English (`en-US`) |
| Pull request titles and descriptions | Brazilian Portuguese (`pt-BR`) |
| Documentation and documentation templates | Equivalent `pt-BR` and `en-US` versions |

Every document must have a Brazilian Portuguese version and an American English version with the same content and links between them. Portuguese documents remain under `docs/`; English versions are under `docs/en-us/`. The README has `README.md` and `README.en-US.md` versions. Templates follow the same pattern. When changing a rule, contract, or example, update both versions in the same documentation PR.

Review discussions may remain in Brazilian Portuguese. Documentation file and directory names use English, such as `docs/language-conventions.md`.

## Terminology and naming

Use business terms consistently in English: `account`, `customer`, `payment`, `transfer`, `deposit`, `withdrawal`, and `balance`, for example. Do not mix translations for the same concept across code, contracts, and directories.

Use American spelling, such as `authorization` and `behavior`. Follow language and tool conventions: lowercase Java packages, `PascalCase` types, `camelCase` methods and fields, and `UPPER_SNAKE_CASE` constants.

Examples include `OpenAccountCommand`, `FindAccountQuery`, `RepositoryReadException`, and `shared`. Existing technical names such as `Command`, `Query`, `features`, `domain`, `adapters`, and `configs` remain in English.

## Commits and pull requests

Write commit content in English, including the scope when present. Examples:

```text
feat(shared): add repository exceptions
docs: define language conventions
fix(accounts): prevent withdrawals with insufficient funds
```

The examples use the format already adopted in the repository. The language rule also applies to squash, merge, and revert commit messages: review the message to keep it in English even when the PR title is in Portuguese.

PRs must describe the problem, change, and validation in Brazilian Portuguese. Code identifiers retain their original form, for example:

```text
Título do PR: feat: adiciona exceptions de repositório ao shared
Validação: Executado clean verify com Java 21, sem falhas.
```

## Bilingual Javadoc

Each Javadoc block must present the en-US description first, followed by an equivalent pt-BR version, with language labels. Descriptions for `@param`, `@return`, and `@throws`, when present, must also include both languages in the same tag without duplicating a tag for the same parameter. Type, method, parameter, and `{@link ...}` reference names remain in English.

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

Use Javadoc-compatible HTML to separate languages rather than relying on Markdown rendering. When revising a contract, update both texts together. This rule does not change the en-US convention for identifiers, application messages, ordinary comments, or commits.

## Applying the convention

The rule applies to new changes. Existing Portuguese text and comments will be aligned when those sections are revised, without requiring renaming or bulk translation in this documentation change.
