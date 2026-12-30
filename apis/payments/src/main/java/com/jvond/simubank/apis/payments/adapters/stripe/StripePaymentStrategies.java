package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import reactor.core.publisher.Mono;

@Configuration(proxyBeanMethods=false)
class StripePaymentStrategies {
    @Bean PaymentStrategy cardStrategy(StripeSandboxGateway gateway,@Value("${banking.payments.methods.card:true}") boolean enabled){return new CardStrategy(gateway,Payment.Method.CARD,enabled);}
    @Bean PaymentStrategy creditCardStrategy(StripeSandboxGateway gateway,@Value("${banking.payments.methods.credit-card:true}") boolean enabled){return new CardStrategy(gateway,Payment.Method.CREDIT_CARD,enabled);}
    @Bean PaymentStrategy debitCardStrategy(StripeSandboxGateway gateway,@Value("${banking.payments.methods.debit-card:true}") boolean enabled){return new CardStrategy(gateway,Payment.Method.DEBIT_CARD,enabled);}
    @Bean PaymentStrategy dynamicCheckoutStrategy(StripeSandboxGateway gateway,@Value("${banking.payments.methods.dynamic-checkout:true}") boolean enabled){return new CheckoutStrategy(gateway,Payment.Method.DYNAMIC_CHECKOUT,"dynamic",enabled);}
    @Bean PaymentStrategy pixStrategy(StripeSandboxGateway gateway,@Value("${banking.payments.methods.pix:true}") boolean enabled){return new CheckoutStrategy(gateway,Payment.Method.PIX,"pix",enabled);}
    @Bean PaymentStrategy boletoStrategy(StripeSandboxGateway gateway,@Value("${banking.payments.methods.boleto:false}") boolean enabled){return new CheckoutStrategy(gateway,Payment.Method.BOLETO,"boleto",enabled);}
    @Bean PaymentStrategy applePayStrategy(StripeSandboxGateway gateway,@Value("${banking.payments.methods.apple-pay:true}") boolean enabled){return new CheckoutStrategy(gateway,Payment.Method.APPLE_PAY,"card",enabled);}
    @Bean PaymentStrategy googlePayStrategy(StripeSandboxGateway gateway,@Value("${banking.payments.methods.google-pay:false}") boolean enabled){return new CheckoutStrategy(gateway,Payment.Method.GOOGLE_PAY,"card",enabled);}

    private record CardStrategy(StripeSandboxGateway gateway,Payment.Method method,boolean allowed) implements PaymentStrategy {
        @Override public boolean enabled(){return allowed&&gateway.configured();}
        @Override public Mono<ProviderResult> start(Payment payment){return gateway.card(payment);}
    }
    private record CheckoutStrategy(StripeSandboxGateway gateway,Payment.Method method,String providerType,boolean allowed) implements PaymentStrategy {
        @Override public boolean enabled(){return allowed&&gateway.configured();}
        @Override public Mono<ProviderResult> start(Payment payment){return payment.pix() == null ? gateway.checkout(payment,providerType) : gateway.pix(payment);}
    }
}
