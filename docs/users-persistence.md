# Persistência e logs do módulo de usuários

**Português (Brasil)** | [English (US)](en-us/users-persistence.md)

## Estrutura

O módulo `users` usa MySQL 8.4 e Spring Data JPA. A escolha do banco atende à estrutura SQL definida para o projeto. O domínio continua independente de JPA, Spring e logging.

```text
apis/users/src/main/
├── java/com/jvond/simubank/apis/users/
│   ├── adapters/persistence/
│   │   ├── JpaUserAdapter.java
│   │   └── jpa/
│   │       ├── UserJpaEntity.java
│   │       ├── UserJpaMapper.java
│   │       └── JpaUserRepository.java
│   ├── configs/UsersPersistenceConfiguration.java
│   └── domain/aggregates/UserState.java
└── resources/db/migration/users/V1__create_users.sql
```

`JpaUserAdapter` fica em `adapters.persistence` e implementa a porta `UserRepository`. Ele converte os modelos, delega as operações ao JPA e trata o contrato reativo, os logs e a tradução de falhas. Não implementa SQL ou consultas com `EntityManager`. O subpacote `jpa` reúne a entidade, o mapper e a interface Spring Data usados pelo adaptador.

`JpaUserRepository` estende `JpaRepository<UserJpaEntity, UUID>`. Essa interface e os métodos de conversão de `UserJpaMapper` são públicos para permitir o uso pelo adaptador no pacote pai. Continuam sendo detalhes da persistência; os casos de uso devem consumir a porta de domínio, não o repositório JPA diretamente.

## Delegação ao JPA

| Porta de domínio | Operação JPA |
| --- | --- |
| `save` | `saveAndFlush` herdado. |
| `findById` | `findById` herdado. |
| `findAll` | `findAll` herdado. |
| `existsById` | `existsById` herdado. |
| `findByEmail` | Assinatura derivada `findByEmail(String)`. |
| `existsByEmail` | Assinatura derivada `existsByEmail(String)`. |
| `findByStatus` | Assinatura derivada `findByStatus(UserStatus)`. |
| `findDueForDeletion` | Assinatura derivada `findByStatusAndDeletionScheduledAtLessThanEqual`. |
| `deleteById` | Rejeição com `ImmediateUserDeletionException`, sem chamar o JPA. |

As buscas por agendamento sempre filtram `DELETION_SCHEDULED` e o prazo. Resultados ausentes completam vazios; verificações de existência emitem `false`. Nenhum desses casos é erro.

`saveAndFlush` permite identificar falhas de gravação antes de emitir sucesso. O repositório Spring Data controla a transação; o resultado é emitido após o retorno da chamada transacionada. O adaptador não usa `@Transactional` sobre um método que apenas devolve `Mono`.

## JPA bloqueante e contrato reativo

JPA/JDBC é bloqueante. Cada operação é adiada até a assinatura e executada em `Mono.fromCallable(...).subscribeOn(...)`, usando um scheduler `boundedElastic` dedicado chamado `users-jpa`.

`UsersPersistenceConfiguration` limita threads e fila. O limite padrão é de 10 threads, acompanhando o tamanho padrão do pool Hikari, e 1.000 tarefas enfileiradas por thread. Saturação do scheduler é propagada como falha, não como sucesso vazio.

Os métodos que retornam `Flux` obtêm uma lista do JPA no worker e depois emitem seus elementos. Isso não é streaming do banco. `findPage` e o lote de exclusão usam paginação do Spring Data para limitar as leituras. Não há `block()` ou `subscribe()` manual no código de produção.

## Estado persistido e concorrência

`UserJpaEntity` guarda identidade, e-mail canônico, nome de exibição, status, datas, estados anteriores ao bloqueio e à exclusão agendada, e uma versão para locking otimista.

O agregado fornece `snapshot()` e `restore(UserState)`. `UserState` valida os dados reconstruídos, incluindo o prazo completo de 90 dias, histórico de bloqueio, datas consistentes e versão não negativa. Restaurar não executa `activate`, `block` ou `scheduleDeletion` e não reinicia as datas.

Uma coluna `@Version` impede que uma cópia desatualizada sobrescreva outra alteração já salva. O domínio carrega a versão como dado, sem importar anotações JPA. Use o usuário emitido por `save`, pois ele contém a versão atualizada.

O banco armazena datas UTC com precisão de microssegundos (`DATETIME(6)`). O mapper normaliza todas as datas para essa precisão; o prazo persistido permanece de 90 dias em relação à solicitação persistida. O limite de uma busca por agendamentos também é truncado para microssegundos para evitar arredondamento para uma data posterior à solicitada.

## Schema

Flyway executa `V1__create_users.sql`; o Hibernate apenas valida o schema (`ddl-auto=validate`). A tabela `users` possui UUID binário, restrição única em `email`, validação dos valores de status, consistência básica das datas e índice em `(status, deletion_scheduled_at)`.

A unicidade é garantida pelo banco, inclusive quando duas solicitações concorrem. O adaptador traduz falhas de leitura para `RepositoryReadException` e de gravação para `RepositoryWriteException`, preservando a causa. A rejeição de exclusão imediata preserva a exception de domínio.

A [camada de features](users-features.md) adiciona confirmação de e-mail e webhook de exclusão física. A migration `V2__create_user_email_verifications.sql` armazena desafios versionados com chave estrangeira `ON DELETE CASCADE`.

## Logging

A API de logs é SLF4J e o backend é Log4j2. O starter padrão de Logback é excluído dos caminhos relevantes. A configuração da aplicação fica em `application/src/main/resources/log4j2-spring.xml`, com saída no console e timestamp UTC.

Cada assinatura recebe um `operationId` próprio, usado em todos os logs daquela tentativa:

| Evento | Nível | Significado |
| --- | --- | --- |
| `started` | INFO | A assinatura iniciou a tentativa, antes de enfileirar o trabalho. |
| `completed` | INFO | A operação terminou com resultado; inclui quantidade e duração. |
| `not_found` | INFO | Consulta vazia ou existência `false`; inclui quantidade zero. |
| `failed` | ERROR | Falha de execução; inclui tipo da exception e duração. |
| `rejected` | WARN | Tentativa de excluir diretamente, sem acesso ao banco. |
| `cancelled` | WARN | A assinatura foi cancelada; trabalho JDBC em andamento ainda pode terminar. |

Não são registrados nome, e-mail, senha, entidade completa ou mensagem bruta da exception de banco. As falhas preservam a causa no objeto de erro retornado, mas o log do adaptador registra apenas o tipo da exception. Logs Hibernate de bind e erro JDBC que podem expor valores são desabilitados na configuração fornecida.

O cancelamento não é uma garantia de rollback do JDBC: uma gravação iniciada pode concluir mesmo após o cancelamento da assinatura. A emissão de uma lista por `Flux` ocorre depois da leitura JPA completa, e o log de conclusão se refere a essa leitura.

## Executar localmente

Copie `.env.example` para `.env` e forneça o usuário e as senhas obrigatórios do banco. O arquivo `.env` é ignorado pelo Git. Com Docker disponível:

```powershell
docker compose --env-file .env up -d mysql
```

O Compose usa o `.env` para o container, mas não exporta essas variáveis para o processo Java. Na sessão que inicia a aplicação, forneça usuário/senha de banco e todas as [variáveis obrigatórias do SimpleMail](users-features.md) por variáveis de ambiente:

```powershell
.\mvnw.cmd package '-DskipTests' '-DskipITs'
java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar
```

| Variável | Padrão ou uso |
| --- | --- |
| `MYSQL_HOST` | `localhost`. |
| `MYSQL_PORT` | `3306`. |
| `MYSQL_DATABASE` | `simubank`. |
| `MYSQL_USERNAME` | Obrigatório, sem valor padrão. |
| `MYSQL_PASSWORD` | Defina a senha do usuário da aplicação. |
| `MYSQL_ROOT_PASSWORD` | Usada apenas pelo Compose para criar o banco. |
| `MYSQL_URL` | Opcional; substitui a URL JDBC montada com host, porta e banco. |
| `MYSQL_POOL_SIZE` | `10`; também define a concorrência do scheduler de persistência. |

O MySQL do Compose usa volume nomeado para os dados e expõe a porta somente em `127.0.0.1`. Alterar credenciais de inicialização no `.env` não altera usuários já criados em um volume existente.

## Verificação

```powershell
.\mvnw.cmd clean verify
```

Docker deve estar em execução. Testcontainers cria bancos MySQL 8.4 isolados com portas dinâmicas; os testes não usam o volume do Compose nem credenciais da aplicação.

Os testes unitários verificam delegação, execução fora das threads reativas, logs, ausência normal de dados, falhas, cancelamento, proteção de exclusão e mapeamento de estado. Os testes MySQL verificam migração, consultas, unicidade, locking otimista e histórico do agregado. O teste da aplicação valida autoconfiguração, migração, injeção da porta e binding SLF4J para Log4j2, também com MySQL real. Os testes de arquitetura continuam verificando o isolamento do domínio.

Referências: [Spring Data JPA](https://docs.spring.io/spring-data/jpa/reference/), [Reactor e chamadas bloqueantes](https://projectreactor.io/docs/core/release/reference/faq.html#faq.wrap-blocking), [logging do Spring Boot](https://docs.spring.io/spring-boot/how-to/logging.html) e [MySQL no Testcontainers](https://java.testcontainers.org/modules/databases/mysql/).

Veja [Configuração SimpleMail e webhook de exclusão](users-features.md) para o segredo obrigatório de verificação, credenciais somente por ambiente e processamento limitado.

## Persistência da credencial de senha

A migration `V3__add_user_passwords.sql` adiciona credencial codificada e data anuláveis para compatibilidade com registros antigos. O cadastro gera o hash antes de salvar; o JPA guarda somente o valor codificado. O mapper o preserva entre mudanças de ciclo de vida e o locking otimista impede substituir uma senha com versão antiga. Veja [Senhas de usuários](users-passwords.md).
