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
- Envio por chave, QR ou código Pix, pagamento de boleto existente, contatos, cartão e limite, 2FA, chave inicial, PIN e exclusão permanecem desabilitados por incompatibilidade ou ausência de dados necessários na API atual.
