# Limites de dependências do domínio

**Português (Brasil)** | [English (US)](en-us/domain-boundaries.md)

## Regra

Uma classe em um pacote `domain` só pode depender de:

- Classes do próprio domínio, incluindo seus subpacotes.
- Contratos e tipos do módulo compartilhado em `com.jvond.simubank.shared..`, conforme a exceção definida para o projeto.
- Tipos de `java..`, incluindo `Optional`, coleções, enums e datas.
- Tipos reativos em `reactor..` e `org.reactivestreams..`.

Não são permitidas dependências de `features`, `adapters`, `configs`, `background`, Spring, bibliotecas de persistência, serialização ou classes internas de outros domínios. A permissão do shared não libera o acesso a qualquer pacote da aplicação.

Os pacotes atuais do shared são preservados. Não é necessário movê-los para um subpacote `domain` para que uma porta possa estender `BaseRepository`.

## Verificação automática

`DomainArchitectureTest`, no módulo `application`, usa ArchUnit para importar as classes de produção no classpath sob `com.jvond.simubank` e aplicar a regra a todos os pacotes `..domain..`. Classes de teste são excluídas dessa varredura.

A verificação considera dependências presentes no bytecode, não apenas chamadas de métodos ou texto de imports: campos, assinaturas, herança, tipos genéricos, anotações e exceptions declaradas também são examinados. Um teste exige que a varredura encontre classes de domínio, evitando uma aprovação vazia.

Os testes da própria regra usam fixtures isoladas para comprovar que:

- Java, `Optional`, tipos reativos, shared e classes do próprio domínio são aceitos.
- Campos, chamadas, herança e genéricos com tipos externos são rejeitados.
- Anotações Spring e exceptions declaradas fora do domínio são rejeitadas.
- Referências diretas ao domínio interno de outro módulo são rejeitadas.

ArchUnit é dependência somente de teste de `application`; não é uma dependência de produção dos domínios. Novos módulos precisam ser incluídos nas dependências da aplicação para compor o classpath verificado, assim como os módulos atuais.

Esta é uma verificação estática de dependências compiladas. Não inspeciona nomes de classes em strings ou chamadas resolvidas apenas por reflexão em tempo de execução.

## Operações tipadas de usuário

`User.requireStatus` recebe `UserOperation`, sem strings ou listas de status nos pontos de chamada. O enum reúne cada operação e os estados que a permitem: `UPDATE_PROFILE`, `ACTIVATE`, `BLOCK`, `UNBLOCK`, `DEACTIVATE`, `SCHEDULE_DELETION` e `CANCEL_DELETION`.

O agregado consulta `operation.isAllowedFor(status)` e sinaliza `InvalidUserStateException` se a transição não for permitida. O agendamento de exclusão também passa pela mesma validação. Esse controle trata estados do usuário; permissões do ator que solicita a operação continuam sendo responsabilidade da futura autorização.

## Executar

Na raiz do repositório, com Java 21:

```powershell
.\mvnw.cmd clean verify
```

Para executar apenas os testes de arquitetura e compilar os módulos necessários:

```powershell
.\mvnw.cmd -pl application -am test -Dtest=DomainArchitectureTest -Dsurefire.failIfNoSpecifiedTests=false
```

Referência: [guia do ArchUnit](https://www.archunit.org/userguide/html/000_Index.html).
