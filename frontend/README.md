
# SimuBank frontend

Prévia estática das 28 telas exportadas do Stitch. Mantém os layouts de PC e celular, com as variantes de tema claro e escuro.

Execute na raiz do repositório com Node.js 22 ou superior.

```powershell
node frontend/server.mjs
```

Abra [Início](http://127.0.0.1:3000/), [Pix e transferências](http://127.0.0.1:3000/#pix), [Cadastro](http://127.0.0.1:3000/#cadastro) ou [Endereço](http://127.0.0.1:3000/#endereco). As movimentações, os contatos e o saldo são dados demonstrativos do Stitch. Os envios que dependem da API exibem um aviso sem criar transações. A consulta de CEP usa o ViaCEP.

`public` pode ser servido por um host estático com a mesma estrutura de pastas. O servidor local aplica cache HTTP e ETag aos arquivos estáticos.
