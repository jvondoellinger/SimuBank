# Deploy no Render

**Português (Brasil)** | [English (US)](en-us/deploy-render.md)

A API e os workers são executados no mesmo Web Service Docker. `render.yaml` declara o plano Free, a porta fornecida pelo Render e o deploy após os checks da `main`. O build do Docker separa dependências Maven, compilação e camadas Spring Boot do runtime Java 21 distroless. O processo roda como usuário sem privilégios. O agente New Relic fica em `/opt/newrelic` e recebe a licença pelo ambiente.

## Configuração inicial

1. Conecte o repositório ao workspace do Render e crie o serviço com o Blueprint. Use as variáveis marcadas `sync: false` como segredos de runtime.
2. Configure as duas URLs TLS do Postgres Supabase e credenciais do banco. Use o session pooler quando precisar de IPv4. Preserve o pepper existente caso o banco já tenha usuários. Configure o Redis com URL `rediss://` e CloudAMQP com URL `amqps://`.
3. Use o remetente verificado e o Client ID e Client Secret da API REST do SendPulse. O adapter SMTP continua disponível para desenvolvimento local. Configure também a licença de ingestão do New Relic.
4. Use a URL HTTPS efetivamente atribuída ao serviço para `USERS_PUBLIC_BASE_URL` e os dois webhooks QStash. Defina as origens reais do frontend em `AUTH_ALLOWED_ORIGINS` e configure os redirecionamentos HTTPS de Checkout. Verifique os proxies de ingresso antes de preencher `AUTH_TRUSTED_PROXY_CIDRS`.
5. Crie o endpoint Stripe no **sandbox**, copie a chave de assinatura e valide o evento vindo da Stripe pela rede pública. Mantenha `DEVELOPER_SUPPORT_ENABLED=false`.
6. Configure as chaves de assinatura QStash no Render. Com `QSTASH_TOKEN` no ambiente do operador, execute `scripts/configure-deletion-job.ps1` e `scripts/configure-scheduled-payment-job.ps1` para registrar os agendamentos. Confira uma entrega externa assinada em cada rota.

O Render verifica `/actuator/health/liveness`. Consulte `/actuator/health` para validar o estado agregado das dependências e use o painel New Relic para conferir transações e logs. Antes de liberar cadastros, valide entrega de e-mail, login, sessão, pagamento sandbox e ambos os jobs na URL pública.

Os webhooks do QStash exigem um IP de saída da lista `QSTASH_WEBHOOK_ALLOWED_CIDRS` e uma assinatura válida. O Blueprint contém a lista IPv4 atual. Atualize-a pelo [endpoint oficial da Upstash](https://api.upstash.com/v2/qstash/ipv4) quando os endereços mudarem e valide uma entrega de cada job após o deploy.

```sh
docker build -t simubank:local .
```

Referências [Docker no Render](https://render.com/docs/docker), [Blueprint](https://render.com/docs/blueprint-spec) e [restrições de SMTP](https://render.com/docs/outbound-connections).
