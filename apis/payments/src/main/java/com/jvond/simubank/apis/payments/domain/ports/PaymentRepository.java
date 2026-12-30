package com.jvond.simubank.apis.payments.domain.ports;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import reactor.core.publisher.Mono;
import java.time.*;
import java.util.UUID;

public interface PaymentRepository {
    Mono<Boolean> insert(Payment payment);
    Mono<Payment> get(UUID id);
    Mono<Payment> lock(UUID id);
    Mono<Payment> lockByIntent(String intentId);
    Mono<Boolean> selectCardOutcome(UUID userId,boolean randomized);
    Mono<Payment> storeCardOutcome(UUID paymentId,boolean expected);
    Mono<Void> storeInstructions(UUID id, com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge pix);
    reactor.core.publisher.Flux<UUID> expiredPix(int limit);
    Mono<Claim> claim(Duration lease);
    Mono<Payment> update(Payment previous,Payment.Status status,String actualMethod,String intent,String session,String action,long refunded);
    Mono<Void> retry(Claim claim,Duration delay);
    Mono<Boolean> registerEvent(String eventId,UUID paymentId);
    reactor.core.publisher.Flux<Payment> findUnfinishedByUser(UUID userId);
    Mono<Void> deleteByUser(UUID userId);
    record Claim(Payment payment,UUID token,int attempts) { }
}
