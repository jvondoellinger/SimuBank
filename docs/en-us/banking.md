# Simulated banking domain

## Identity and privacy

Users owns access identity. Clients represents an adult individual, with one client per user, a unique immutable CPF, full name, birth date and Brazilian address. ViaCEP validates postal codes and available postal fields. Building number and complement are self-declared. Personal data must stay out of logs, integration events and Stripe metadata.

Changes require a code delivered to the verified email address. Each challenge is bound to the exact request and version, expires and limits attempts. Confirmation requires an authenticated session.

## Deletion and retention

Articles 6, 12, 15, 16 and 18 of the [LGPD](https://planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709compilado.htm) address minimization, anonymization, ending processing and specific retention grounds. The 30-day cancellation window is a SimuBank policy.

Articles 1 and 67 of [BCB Circular 3,978/2020](https://normativos.bcb.gov.br/Lists/Normativos/Attachments/50905/Circ_3978_v5_L.pdf) establish a minimum ten-year retention period for specified records of institutions authorized to operate by the Central Bank of Brazil. The current scope is a virtual-balance simulator with test-mode payments. Sector-specific obligations must be reassessed if the operating model changes.

After permanent deletion, the implementation plan requires:

- Revoke sessions and erase client data, CPF, addresses without other owners and verification challenges.
- Close the virtual account, cancel scheduled payments and prevent new transactions.
- Resolve pending operations idempotently and remove identifiers, personal descriptions and reidentification links from history. Erase data lacking a lawful retention basis if effective anonymization cannot be demonstrated.
- Retain only legally required records or effectively anonymized records for legitimate purposes. Define retention periods and restricted access for specific legal grounds.
- Cover queues, copies and backups under their expiration policies, and prevent restoration from reprocessing erased data.
- Map Stripe and other processors. Real developer support has its own purpose and policy.

These are technical privacy requirements. Legal and operational assessment must cover actual data processing, including logs, backups, vendors and applicable retention obligations.

## Payments, accounts and statements

Accounts owns virtual BRL balances, journal entries, reservations, internal transfers and scheduled payments. Money uses integer minor units. Payments uses Stripe sandbox with a Strategy per payment method and availability based on account, currency and country. Only test keys and test events are accepted.

Card roulette assigns one expected success and one expected decline to every pair of valid attempts per account, in randomized order. Actual provider results prevail. Official test identifiers replace real card data.

Statements projects payment and ledger events, with status, time, method, amount and refunds. Events must be idempotent and versioned. Stripe webhook authentication uses raw-body signature verification, timestamp validation, rotating signing secrets and origin verification. Structured logs record identifiers and transitions without sensitive data.

Real developer support is a separate, initially disabled endpoint returning a configured Stripe Payment Link.

## Module integration

Business modules depend exclusively on Shared. Events recorded in the originating transaction are delivered through Spring events via an R2DBC outbox. Consumers tolerate duplicate and out-of-order delivery. Durations, attempts, intervals, limits and credentials are environment-configurable.

## Technical references

- [Stripe testing](https://docs.stripe.com/testing)
- [Payment method support](https://docs.stripe.com/payments/payment-methods/payment-method-support)
- [Stripe webhooks](https://docs.stripe.com/webhooks)
- [ViaCEP](https://viacep.com.br/)
- [Spring Modulith events](https://docs.spring.io/spring-modulith/reference/events.html)
