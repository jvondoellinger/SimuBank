package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Method;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
final class DebitCardStrategy implements PaymentStrategy {
    private final StripeCard card;
    private final boolean allowed;
    private final String approvedCard;

    DebitCardStrategy(
            StripeCard card,
            @Value("${banking.payments.methods.debit-card:true}") boolean allowed,
            @Value("${banking.payments.roulette.approved-debit-test-method:pm_card_visa_debit}") String approvedCard) {
        this.card = card;
        this.allowed = allowed;
        this.approvedCard = StripeCard.testMethod(approvedCard);
    }

    @Override
    public Method method() {
        return Method.DEBIT_CARD;
    }

    @Override
    public boolean enabled() {
        return allowed && card.configured();
    }

    @Override
    public Mono<ProviderResult> start(PaymentIntent intent) {
        return card.start(intent, approvedCard);
    }
}
