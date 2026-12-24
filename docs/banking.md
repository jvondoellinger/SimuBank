# Domínio bancário simulado

## Identidade e privacidade

A conta de acesso pertence a Users. Clients representa uma pessoa física maior de idade, com CPF único e imutável, nome completo, data de nascimento e endereço brasileiro. Há um cliente por usuário. ViaCEP valida CEP e componentes postais disponibilizados pelo serviço. Número e complemento são declarados pelo cliente. Dados pessoais devem permanecer fora dos logs, eventos de integração e metadados Stripe.

A alteração cadastral exige um código enviado ao e-mail verificado. Cada desafio é vinculado à solicitação exata e sua versão, expira e limita tentativas. A confirmação exige sessão autenticada.

## Exclusão e retenção

Os arts. 6, 15, 16 e 18 da [LGPD](https://planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709compilado.htm) orientam a minimização, o encerramento do tratamento e as hipóteses específicas de conservação. O art. 12 distingue dados anonimizados de dados que ainda permitem reidentificação. Os 30 dias são a janela de cancelamento definida pelo SimuBank.

A [Circular BCB 3.978/2020](https://normativos.bcb.gov.br/Lists/Normativos/Attachments/50905/Circ_3978_v5_L.pdf), arts. 1 e 67, estabelece retenção mínima de dez anos para determinados registros de instituições autorizadas a funcionar pelo Banco Central. O escopo atual é um simulador de saldo virtual e pagamentos em ambiente de teste. A aplicação de obrigações setoriais deve ser reavaliada se o modelo operacional mudar.

Após a exclusão definitiva, o plano de implementação prevê:

- Revogar sessões e apagar cadastro, CPF, endereço sem outros titulares e desafios de confirmação.
- Encerrar a conta virtual, cancelar agendamentos e impedir novas operações.
- Resolver operações pendentes de maneira idempotente e remover identificadores, descrições pessoais e vínculos que permitam reidentificação do histórico. Quando a anonimização efetiva não puder ser demonstrada, eliminar os dados sem base legal de conservação.
- Conservar somente os registros exigidos por obrigação legal ou os efetivamente anonimizados para fins legítimos. Definir prazo e acesso restrito para registros com base legal específica.
- Aplicar o prazo a cópias, filas e backups conforme sua política de expiração. Evitar o reprocessamento de dados excluídos durante restauração.
- Mapear o tratamento da Stripe e de outros fornecedores. Dados reais de colaboração com o desenvolvedor seguem finalidade e política próprias.

As regras são requisitos técnicos de privacidade. A avaliação jurídica e operacional deve considerar os tratamentos efetivamente realizados, incluindo logs, backups, fornecedores e eventuais obrigações de guarda aplicáveis.

## Pagamentos, contas e extratos

- Accounts é responsável pelo saldo virtual em BRL, lançamentos, reservas, transferências internas e agendamentos. Valores monetários usam unidades mínimas inteiras.
- Payments integra a Stripe em sandbox e define uma Strategy por modalidade. A disponibilidade depende da conta, país e moeda. A chave aceita tem prefixo de teste e eventos devem indicar ambiente de teste.
- A roleta de cartões opera sobre tentativas válidas por conta. Cada par contém um resultado esperado de aprovação e um de recusa, cuja ordem é sorteada. O resultado efetivo do provedor prevalece. A roleta usa identificadores oficiais de teste e dispensa dados reais de cartão.
- Statements projeta eventos de pagamentos e lançamentos, incluindo situação, horário, modalidade, valor e estornos. Eventos devem ser idempotentes e versionados.
- Webhooks Stripe exigem assinatura do corpo original, janela temporal, rotação de chaves e validação de origem na camada de Authentication. Logs estruturados registram identificadores e transições sem dados sensíveis.
- A colaboração real com o desenvolvedor é uma rota independente, inicialmente desabilitada, que retorna um Stripe Payment Link configurado.

## Integração entre módulos

Os módulos de negócio dependem exclusivamente de Shared. Eventos registrados na transação de origem são entregues pelo mecanismo de eventos Spring por meio de uma outbox R2DBC. Consumidores devem tolerar entrega repetida e fora de ordem. A aplicação define propriedades de duração, tentativas, intervalos, limites e credenciais por ambiente.

## Referências técnicas

- [Stripe Sandbox e cartões de teste](https://docs.stripe.com/testing)
- [Compatibilidade de métodos de pagamento](https://docs.stripe.com/payments/payment-methods/payment-method-support)
- [Webhooks Stripe](https://docs.stripe.com/webhooks)
- [ViaCEP](https://viacep.com.br/)
- [Spring Modulith Events](https://docs.spring.io/spring-modulith/reference/events.html)
