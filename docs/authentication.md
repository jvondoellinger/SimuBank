# Módulo de autenticação

**Português (Brasil)** | [English (US)](en-us/authentication.md)

Authentication cuida do login, emissão e renovação de sessões, rate limiting e proteção HTTP. Users realiza o cadastro em `POST /api/users/register` e os desafios de e-mail. O contrato reativo `AccountIdentityLookup` do shared fornece apenas a validação de credenciais e o estado mínimo da identidade (ID, versão e permissão de acesso). O hash Argon2id com salt e pepper permanece em Users. Apenas contas ACTIVE iniciam sessão; Firebase permanece previsto para login social.

Cada sessão possui UUID e número sequencial atribuído pelo Redis. Cada token possui jti individual, tipo, versão da conta, emissão e expiração. O JWT interno é assinado HS256 e criptografado JWE DIR/A256GCM com chaves independentes. Os cookies de acesso e renovação são HttpOnly, Secure, SameSite=Lax, Path=/ e prefixo __Host-. O corpo HTTP contém apenas os horários de renovação e expiração.

O cliente chama a renovação após 10 minutos. O Redis compartilhado utiliza Lua atômico para substituir o par anterior, validar sessões, revogar tokens e expulsar a sessão mais antiga quando o limite for atingido. Cada jti revogado permanece na blacklist até expirar. A versão e o estado da conta são consultados em acessos protegidos. Falhas do Redis impedem acesso.

## Rotas

- POST /api/users/register — cadastro e solicitação de confirmação
- POST /api/authentication/login — login e cookies
- POST /api/authentication/refresh — rotação
- POST /api/authentication/logout — revogação e remoção dos cookies
- GET /api/authentication/sessions — lista sessões
- DELETE /api/authentication/sessions/{id} — revoga sessão própria
- GET /api/authentication/users/{userId}/sessions — lista sessões de um usuário para administrador
- DELETE /api/authentication/users/{userId}/sessions/{sessionId} — revoga sessão de um usuário para administrador
- POST /api/users/deletion/cancellation — solicita código
- POST /api/users/deletion/cancellation/confirm — confirma código e restaura estado prévio

Conta DELETION_SCHEDULED não inicia sessão normal. O código de cancelamento possui propósito separado, vinculado à versão da conta, e-mail e usuário. Validade de 15 minutos, intervalo de reenvio de um minuto, 3 solicitações e 5 tentativas por hora. O limite afeta o desafio. Após confirmar, o usuário pode fazer login se ACTIVE.

Spring Security WebFlux autentica os cookies JWE por meio de `SecurityWebFilterChain` e propaga a sessão verificada como principal no contexto reativo. Login usa `ReactiveAuthenticationManager`. Users recebe a identidade pelo contrato `CurrentActor` e aplica a propriedade do recurso. Listagem de usuários, criação administrativa, bloqueio e desbloqueio exigem administrador. O cadastro público, login, confirmação de e-mail, recuperação de senha e cancelamento por código são as exceções explícitas à autenticação de sessão. Renovação usa o cookie refresh e logout aceita a sessão de acesso ou refresh. As demais rotas exigem autenticação. A proteção CSRF de cookies exige Origin exata nas operações autenticadas que alteram estado, no login e no cadastro. Desafios públicos autenticam a finalidade pelo código e têm limite por IP. O limite IP usa endereço da conexão, sem confiar em cabeçalhos arbitrários. Para Render, configure AUTH_TRUSTED_PROXY_CIDRS com as redes de ingresso verificadas. Somente conexões dessas redes podem fornecer o cabeçalho autorizado (CF-Connecting-IP por padrão). O Render documenta a proteção desse cabeçalho pela Cloudflare em serviços públicos. O webhook QStash mantém autenticação por assinatura.

O formulário HTML de confirmação de e-mail usa o filtro CSRF do Spring Security. Ao abrir `GET /users/verify`, o navegador recebe um cookie HttpOnly e o formulário recebe um token mascarado no campo oculto `_csrf`. O POST exige os dois, além do código de e-mail. Se a validação CSRF falhar, o servidor responde com 403 antes de confirmar a conta. Em HTTPS, o cookie `__Host-simubank-csrf` usa Secure, Path=/ e SameSite=Lax.

As operações de escrita da API autenticadas por cookie continuam exigindo um único cabeçalho Origin com valor permitido, mesmo se o cliente enviar um token CSRF. Os desafios públicos da API e os webhooks usam validações próprias e dispensam o token do formulário.

## Configuração

| Variável de ambiente | Padrão |
| --- | --- |
| AUTH_ISSUER / AUTH_AUDIENCE | simubank / simubank-api |
| AUTH_SIGNING_KEY / AUTH_ENCRYPTION_KEY | chaves independentes Base64 de 32 bytes |
| AUTH_ACCESS_LIFETIME | 15m |
| AUTH_RENEW_AFTER | 10m |
| AUTH_REFRESH_LIFETIME | 7d |
| AUTH_MAX_SESSION_LIFETIME | 30d |
| AUTH_MAX_ACTIVE_SESSIONS | 3 |
| AUTH_REDIS_URL | redis://localhost:6379 |
| AUTH_ACCESS_COOKIE / AUTH_REFRESH_COOKIE | __Host-simubank-access / __Host-simubank-refresh |
| AUTH_COOKIE_SECURE / AUTH_COOKIE_SAME_SITE | true / Lax |
| AUTH_ALLOWED_ORIGINS | https://localhost |
| AUTH_RATE_MAX_REQUESTS / AUTH_RATE_WINDOW | 20 / 1m |
| AUTH_ADMINISTRATOR_IDS | vazio |
| AUTH_TRUSTED_PROXY_CIDRS | vazio |
| AUTH_TRUSTED_CLIENT_IP_HEADER | CF-Connecting-IP |

Em produção use HTTPS, Redis rediss:// compartilhado, origens exatas do frontend e segredos fora do Git. Para HTTP local, configure explicitamente nomes sem __Host-, Secure=false e origem local.

Erros incluem INVALID_TOKEN, EXPIRED_TOKEN, TOKEN_REVOKED, INVALID_CREDENTIALS, EMAIL_NOT_VERIFIED, ACCOUNT_UNAVAILABLE, SESSION_NOT_FOUND, RENEWAL_NOT_DUE, TOO_MANY_ATTEMPTS, ACCESS_DENIED e AUTHENTICATION_UNAVAILABLE.

Referências: [Nimbus JOSE JWT](https://connect2id.com/products/nimbus-jose-jwt/examples/signed-and-encrypted-jwt), [OWASP Session Management](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html) e [Render e IP de origem](https://render.com/articles/host-pocketbase-on-render).
