package com.jvond.simubank.apis.payments.domain.ports;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge;
import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import java.time.*;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface PaymentRepository {
	Mono<Boolean> insert(Payment payment);

	Mono<Payment> get(UUID id);

	Mono<Payment> lock(UUID id);

	Mono<Payment> lockByIntent(String intentId);

	Mono<Boolean> selectCardOutcome(UUID userId, boolean randomized);

	Mono<Payment> storeCardOutcome(UUID paymentId, boolean expected);

	Mono<Void> storeInstructions(UUID id, PixCharge pix);

	Flux<UUID> expiredPix(int limit);

	Mono<Claim> claim(Duration lease);

	Mono<Payment> update(
		Payment previous,
		Payment.Status status,
		ActualPaymentMethod actualMethod,
		String intent,
		String session,
		String action,
		long refunded
	);

	Mono<Void> retry(Claim claim, Duration delay);

	Mono<Boolean> registerEvent(String eventId, UUID paymentId);

	Flux<Payment> findUnfinishedByUser(UUID userId);

	Mono<Void> deleteByUser(UUID userId);

	record Claim(
		Payment payment,
		UUID token,
		int attempts
	) {
	}
}
