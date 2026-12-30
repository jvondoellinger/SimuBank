# SimuBank frontend

Frontend do SimuBank com as telas responsivas do Stitch. O visitante começa pelo login do Stitch. Boas-vindas, cadastro e recuperação fazem parte do fluxo público. As telas bancárias exigem confirmação de sessão pela API.

## Executar localmente

Execute na raiz do repositório com Node.js 22 ou superior.

```powershell
$env:SIMUBANK_API_ORIGIN = 'http://localhost:8080'
node frontend/server.mjs
```

Abra [SimuBank](http://127.0.0.1:3000/). A API usada em desenvolvimento precisa aceitar essa origem na sua configuração atual. Como alternativa, `SIMUBANK_FRONTEND_PORT` define a porta da prévia.

## Cloudflare Pages

Publique `frontend/public` como um deployment de Pages com suporte a `_worker.js`. O Worker do frontend encaminha `/api/` à API existente no Render e verifica a sessão antes de entregar as telas. Ele mantém a origem da requisição e as configurações dos cookies retornadas pelo backend. [Cloudflare Pages advanced mode](https://developers.cloudflare.com/pages/functions/advanced-mode/)

## Integração

- O painel consulta cliente, sessão, saldo, lançamentos e agendamentos. O extrato tem paginação, filtros na página e histórico de status.
- Os métodos retornados pela API determinam quais depósitos e agendamentos são oferecidos. O frontend acompanha o estado, abre o checkout quando recebido e solicita estorno apenas para operações elegíveis.
- A conta permite editar os dados com código de confirmação, revogar sessões e sair. Clientes autenticados sem cadastro bancário podem completar a abertura.
- O painel exibe o telefone com DDD 00 e uma chave aleatória exclusiva da conta. Para enviar Pix ou transferir saldo, escolha CPF, e-mail verificado, telefone ou chave aleatória. Para receber, gere uma cobrança própria com QR Code e Pix Copia e Cola. A janela acompanha o pagamento por até dez minutos e permite atualizar a situação manualmente. O extrato permite reabrir a cobrança.
- Transferências internas imediatas e agendadas usam saldo virtual e continuam disponíveis sem Stripe. Compras, depósitos e emissão de boleto dependem dos métodos habilitados. Na aba de agendamentos, retome pagamentos que aguardam ação.
- No login, é possível reenviar a confirmação de e-mail ou cancelar uma exclusão agendada por código.
- A interface não oferece leitura de chaves ou códigos Pix externos, pagamento por linha digitável, contatos, limite de cartão, PIN, 2FA ou solicitação de exclusão. A sessão não expõe o ID de usuário necessário para solicitar a exclusão.

## Testes

Execute `node --test frontend/worker.test.mjs` na raiz para validar o Worker.

A suíte de interface usa respostas fictícias, intercepta a rede e cobre celular e desktop nos dois temas. Requer Edge instalado ou Chrome com `BROWSER_CHANNEL=chrome`.

```powershell
$tools = Join-Path $env:TEMP "simubank-ui"
npm.cmd install --prefix $tools --ignore-scripts playwright-core@1.66.1
$env:NODE_PATH = Join-Path $tools "node_modules"
node frontend/banking.e2e.cjs
```
