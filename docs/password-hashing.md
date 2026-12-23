# Hash de senhas com Argon2id

**Português (Brasil)** | [English (US)](en-us/password-hashing.md)

## Contrato e implementação

`shared.passwords.PasswordHasher` fornece `Mono<String> hash(char[] password)` e `Mono<Boolean> matches(char[] password, String encodedHash)`. O adapter é `shared.adapters.passwords.argon2.Argon2idPasswordHasher`. O serviço não altera o array do chamador: mantenha-o inalterado até a conclusão e limpe-o depois. Não use `block()` no fluxo de uma feature WebFlux; componha o `Mono`.

O módulo oferece infraestrutura reutilizável. Cadastro, persistência de credenciais, troca mediante senha atual e recuperação de senha estão em [Senhas de usuários](users-passwords.md). A autenticação de sessão permanece uma etapa futura. Não há operação de descriptografia.

## Salt e pepper

Cada hash recebe um salt aleatório gerado pelo Spring Security Crypto. Primeiro é calculado `Base64(HMAC-SHA-256(pepper, UTF-8(password)))`; esse resultado é processado pelo Argon2id, usando Bouncy Castle. A entrada não é normalizada ou aparada. UTF-16 inválido é rejeitado. As cópias temporárias controladas de caracteres, bytes UTF-8 e digest são limpas; Strings internas das bibliotecas dependem do coletor de lixo.

O resultado armazenável começa com `{argon2id-hmac-sha256-v1}` e inclui o formato PHC do Argon2id: algoritmo, versão, memória, iterações, paralelismo, salt e hash. O identificador versiona a composição com HMAC. Armazene o resultado completo; ele não contém o pepper nem a senha. O salt é público e fica no próprio resultado.

`PASSWORD_PEPPER` é obrigatório e deve conter Base64 de 32 a 64 bytes aleatórios, fornecido por variável de ambiente e mantido fora do banco e do código-fonte. O `.env.example` deixa esse campo vazio. Gere uma vez, guarde no gerenciador de segredos e reutilize o mesmo valor entre inicializações e instâncias. Trocar ou perder o pepper impede verificar hashes existentes; esta etapa não implementa chaveiro de peppers antigos nem migração automática.

Exemplo PowerShell para gerar o valor no ambiente **sem imprimi-lo**; guarde-o com segurança antes de encerrar a sessão:

```powershell
$passwordPepperBytes = [byte[]]::new(32)
[System.Security.Cryptography.RandomNumberGenerator]::Fill($passwordPepperBytes)
$env:PASSWORD_PEPPER = [Convert]::ToBase64String($passwordPepperBytes)
[Array]::Clear($passwordPepperBytes, 0, $passwordPepperBytes.Length)
```

## Configuração de recursos

`shared.configs.PasswordHashingProperties` é um objeto imutável validado, vinculado por `@ConfigurationProperties("shared.password-hashing")`. `PasswordHashingConfiguration` registra esse objeto e o scheduler; o adapter recebe ambos por construtor. O `toString()` da configuração oculta seus valores.

| Variável | Padrão | Efeito |
| --- | --- | --- |
| `PASSWORD_PEPPER` | Sem padrão | Pepper secreto em Base64. |
| `PASSWORD_HASH_MEMORY_KIB` | `19456` | Memória Argon2 por geração, em KiB: 19 MiB. |
| `PASSWORD_HASH_ITERATIONS` | `2` | Iterações por geração. |
| `PASSWORD_HASH_PARALLELISM` | `1` | Parâmetro de paralelismo do Argon2id. |
| `PASSWORD_HASH_SALT_LENGTH` | `16` | Salt em bytes. |
| `PASSWORD_HASH_LENGTH` | `32` | Hash Argon2 em bytes. |
| `PASSWORD_HASH_MAX_CONCURRENCY` | `1` | Máximo de workers simultâneos. |
| `PASSWORD_HASH_QUEUE_CAPACITY` | `64` | Capacidade de fila por worker. |
| `PASSWORD_HASH_VERIFICATION_MAX_MEMORY_KIB` | `65536` | Limite aceito no hash armazenado: 64 MiB. |
| `PASSWORD_HASH_VERIFICATION_MAX_ITERATIONS` | `4` | Máximo de iterações aceito na verificação. |
| `PASSWORD_HASH_VERIFICATION_MAX_PARALLELISM` | `2` | Máximo de paralelismo aceito na verificação. |

As propriedades correspondentes são `memory-kib`, `iterations`, `parallelism`, `salt-length`, `hash-length`, `max-concurrency`, `queue-capacity`, `verification-max-memory-kib`, `verification-max-iterations` e `verification-max-parallelism`, sob o prefixo acima.

O padrão de 19 MiB, duas iterações e paralelismo um segue a configuração mínima recomendada pela [OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html), com concorrência um para conter RAM e CPU totais. O consumo inclui também o restante da JVM. Custos menores são permitidos para ajustes locais, mas reduzem resistência a ataques; calibre antes de produção. Não há benchmark de desempenho para o hardware de produção nesta etapa.

A configuração aceita memória de pelo menos `8 * parallelism` KiB e no máximo 262144 KiB, iterações de 1 a 10, paralelismo de 1 a 4, salt de 16 a 64 bytes e hash de 32 a 64 bytes. Limites de verificação devem comportar os custos de geração. Concorrência e fila devem ser positivas. Configuração inválida impede inicialização, sem mostrar o pepper.

## Execução e verificação

Argon2 é executado sob demanda em um scheduler bounded elastic dedicado chamado `password-hashing`; não roda no event loop. Fila cheia gera `PasswordHashingException`, sem executar trabalho ilimitado. Cancelar a assinatura não garante interromper um hash já em andamento.

A verificação usa os parâmetros presentes no resultado armazenado, dentro dos limites configurados, permitindo ajustar os custos de novos hashes sem invalidar automaticamente os anteriores. Não há rehash automático: o futuro fluxo de autenticação decidirá quando atualizar o hash.

Senha ou pepper diferentes retornam `false`. Hash ausente, malformado, com esquema/versão não suportados ou custos acima dos limites também retorna `false`, antes de alocar memória Argon2. Falhas técnicas são emitidas como `shared.exceptions.PasswordHashingException`, sem causa bruta ou dados secretos. Logs contêm apenas operação, identificador, resultado e tipo de erro; nunca senha, pepper, salt ou hash.

Execute `.\mvnw.cmd clean verify` com Java 21 e Docker. Os testes cobrem salts diferentes, senha correta/incorreta, troca de pepper, interoperabilidade com Spring Argon2id, mudança de parâmetros, rejeição de custos excessivos, execução fora de threads reativas, UTF-16 inválido, logs, binding de configuração e integração do bean na aplicação.
