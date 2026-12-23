# Persistência PostgreSQL/R2DBC e Supabase

**Português (Brasil)** | [English (US)](en-us/users-persistence.md)

## Estrutura

O módulo `users` usa PostgreSQL com Spring Data R2DBC. Os adaptadores continuam em `adapters.persistence`; entidades de persistência, mappers, repositórios Spring Data e transações ficam em `adapters.persistence.r2dbc`. O domínio e suas portas permanecem independentes dessas implementações.

- `R2dbcUserAdapter` implementa `UserRepository` e `UserDeletionRepository`.
- `R2dbcEmailVerificationAdapter` implementa `EmailVerificationRepository`.
- `R2dbcUserRepository` e `R2dbcEmailVerificationRepository` estendem `R2dbcRepository`.
- `UserR2dbcMapper` e `EmailVerificationR2dbcMapper` traduzem snapshots e entidades de persistência.
- `UserVerificationR2dbcTransactions` compõe operações com `TransactionalOperator`.
- `PersistenceOperations` registra os resultados e traduz falhas técnicas.

As operações padrão são delegadas ao Spring Data. Consultas especiais ficam nas interfaces dos repositórios: paginação ordenada, seleção de lote vencido, lock e exclusão condicional. SQL não fica no adaptador nem nas features.

## Fluxo reativo

O driver `r2dbc-postgresql` executa I/O não bloqueante. As operações são adiadas até a assinatura, sem `Mono.fromCallable`, scheduler de persistência ou adaptação de chamadas JDBC. As consultas múltiplas retornam `Flux`; a feature de página reúne somente os itens limitados pela consulta e retorna `Pagination<User>`.

A aplicação não chama `block()` nem `subscribe()` manualmente. O Flyway utiliza JDBC apenas na inicialização para executar migrations. Não há JPA, Hibernate ou Hikari no fluxo de requisições.

## Concorrência e transações

As entidades de persistência usam `@Version` do Spring Data. Uma versão nula identifica um registro novo, mesmo com UUID gerado pela aplicação. Uma atualização com versão obsoleta falha; não recria uma linha removida. Use o agregado emitido por `save`, que contém a versão atualizada.

Ao salvar um desafio de e-mail, uma transação bloqueia o usuário com `SELECT ... FOR UPDATE`, confere a versão lida pelo caso de uso e salva o desafio com sua própria versão. A ativação e o consumo do código ocorrem na mesma transação reativa. Uma falha em qualquer gravação reverte ambas, inclusive quando a versão do desafio está desatualizada.

A exclusão física usa um único `DELETE` condicionado a UUID, versão, `DELETION_SCHEDULED` e prazo vencido. Uma alteração concorrente ou cancelamento torna o candidato inelegível. A chave estrangeira remove o desafio com `ON DELETE CASCADE`. `deleteById` continua rejeitando exclusão imediata.

Paginação usa `ORDER BY created_at, id`, `LIMIT` e `OFFSET`. O deslocamento é calculado como `long`, evitando overflow de `int`. O lote de exclusão ordena por prazo e UUID. Índices compostos cobrem a ordenação de páginas, páginas filtradas por status e lotes vencidos; a unicidade de e-mail tem seu próprio índice.

A recuperação de senha usa a porta `PasswordRecoveryRepository` e o adapter `R2dbcPasswordRecoveryAdapter`. A seleção do usuário por e-mail adquire um bloqueio de linha PostgreSQL dentro de uma transação para serializar emissão, tentativas e consumo entre instâncias. O consumo e a substituição da senha são atômicos e usam o versionamento dos registros. Contadores de recuperação são independentes da confirmação de cadastro e do status do usuário.

## Migrations e dados existentes

O Flyway usa `classpath:db/migration/postgresql/users` e o schema `simubank`. A baseline PostgreSQL `V1__create_users_and_email_verifications.sql` inclui usuários, desafios, credenciais opcionais, restrições e índices. UUID é nativo; datas usam `TIMESTAMP(6) WITH TIME ZONE`. Os mappers truncam instantes para microssegundos, preservando o prazo em relação à solicitação persistida. A migration `V2__shorten_user_deletion_delay.sql` recalcula os agendamentos anteriores de 90 dias para 30 dias completos (720 horas), a partir da solicitação original, e incrementa a versão dos registros alterados.

A migration `V3__create_user_password_recoveries.sql` cria a tabela `user_password_recoveries` com uma linha por usuário, digest do desafio, versão da conta, janela de uma hora, contadores e timestamps. A chave estrangeira possui `ON DELETE CASCADE`, removendo os dados de recuperação junto ao usuário.

As migrations MySQL antigas são mantidas como histórico, em outro diretório; a aplicação não as executa. Essa baseline cria um banco PostgreSQL novo. Não migra registros MySQL nem transforma tabelas PostgreSQL existentes em outro schema. Dados existentes exigem uma migração de dados separada, com verificação de UUIDs, datas, versões e hashes. O volume MySQL anterior não é removido.

`simubank` é um schema próprio, fora do `public` normalmente exposto na Data API do Supabase. Não o adicione aos schemas expostos nem conceda acesso a `anon`/`authenticated` para essa integração de backend. Se a arquitetura passar a expor tabelas pela Data API, privilégios e RLS precisam ser definidos para esse novo fluxo.

## Configuração

| Variável | Uso |
| --- | --- |
| `DB_R2DBC_URL` | URL reativa; padrão local `r2dbc:postgresql://localhost:5432/simubank`. |
| `DB_JDBC_URL` | URL JDBC do mesmo banco, usada apenas pelo Flyway; padrão local `jdbc:postgresql://localhost:5432/simubank`. |
| `DB_USERNAME`, `DB_PASSWORD` | Credenciais obrigatórias, sem valores sensíveis padrão. |
| `DB_POOL_SIZE` | Máximo de conexões R2DBC; padrão 5, tamanho inicial 0. |
| `DB_MIGRATION_USERNAME`, `DB_MIGRATION_PASSWORD` | Credenciais opcionais de migration; quando ausentes, usam as credenciais do banco acima. |
| `DB_DATABASE`, `DB_PORT` | Inicialização e porta local do Compose; padrões `simubank` e `5432`. |

Não coloque usuário e senha dentro das URLs. `.env.example` contém apenas placeholders e parâmetros locais. O Compose lê `.env`; o processo Java deve receber as variáveis pelo ambiente ou configuração da IDE. Spring Boot não carrega `.env` automaticamente.

```powershell
docker compose --env-file .env up -d postgres
.\mvnw.cmd -pl application -am package -DskipTests
java -jar application/target/simubank-application-0.0.1-SNAPSHOT.jar
```

## Conectar ao Supabase

No painel do projeto, abra **Connect** e copie os dados de conexão. Use conexão direta para backend persistente com acesso IPv6, ou o pooler em **Session mode** quando precisar de IPv4. O host e o usuário do pooler são específicos do projeto; copie-os do painel.

Configure `DB_R2DBC_URL` com o formato `r2dbc:postgresql://<host>:5432/postgres?sslMode=VERIFY_FULL` e `DB_JDBC_URL` com `jdbc:postgresql://<host>:5432/postgres?sslmode=verify-full`. Configure credenciais separadamente. O endpoint JDBC de migrations deve suportar sessão completa; prefira a conexão direta, ou Session mode quando a rede exigir IPv4. Não use o pooler em Transaction mode nesta configuração: os padrões do driver usam prepared statements e as migrations precisam de semântica de sessão.

A identidade de migrations precisa poder criar o schema e seus objetos; a identidade de execução precisa de acesso às tabelas desse schema. Um papel separado de execução pode receber somente os privilégios necessários. O acesso usa credenciais PostgreSQL, não a chave da Data API, e não integra Supabase Auth. O usuário do SimuBank continua sendo o agregado do projeto.

A integração hospedada exige os dados do seu projeto. Os testes deste PR usam PostgreSQL real local via Testcontainers; não acessam nem modificam um projeto Supabase.


Para `VERIFY_FULL`, baixe o certificado CA oficial em **Database Settings → SSL Configuration → Download Certificate**. Acrescente `sslRootCert=<caminho-absoluto-do-PEM>` à query da URL R2DBC e `sslrootcert=<caminho-absoluto-do-PEM>` à JDBC. No Windows, use barras `/` e codifique espaços na URL. O JDBC procura um arquivo raiz local por padrão; apenas definir `verify-full` não fornece esse certificado. Mantenha a verificação de CA e hostname habilitada.

## Logs e falhas

SLF4J + Log4j2 registram início, sucesso, ausência, rejeição, erro e cancelamento com operação, ID de correlação e duração. Leituras múltiplas contam os elementos emitidos sem armazenar a consulta inteira. Ausência não é erro. Falhas são traduzidas para `RepositoryReadException` ou `RepositoryWriteException`, preservando a causa; exclusão imediata preserva sua exception de domínio.

Logs não incluem e-mail, nome, códigos, hashes, senha, entidade completa ou mensagem bruta do banco. Os loggers do driver e do cliente SQL que poderiam expor valores ficam desabilitados. O tratamento HTTP reconhece unicidade PostgreSQL por SQLSTATE `23505` e locking otimista como conflito `409`, sem expor detalhes SQL.

Cancelar uma assinatura é propagado ao driver e registrado; isso não promete desfazer uma instrução autocommit que o banco já tenha concluído. Operações compostas usam transação reativa para preservar sua atomicidade.

## Validação

Execute `.\mvnw.cmd clean verify` com Java 21 e Docker. Os testes usam PostgreSQL 17 isolado, sem credenciais reais nem o volume local. Cobrem mapeamento, execução reativa, delegação, logs sem dados pessoais, falhas, cancelamento, unicidade, versões obsoletas, paginação, rollback de ativação, exclusão concorrente e cascata. As features HTTP e os limites do domínio continuam testados.

Referências: [Spring Data R2DBC](https://docs.spring.io/spring-data/relational/reference/r2dbc.html), [driver PostgreSQL](https://github.com/pgjdbc/r2dbc-postgresql), [conexões Supabase](https://supabase.com/docs/guides/database/connecting-to-postgres).
