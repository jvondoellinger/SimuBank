package com.jvond.simubank.apis.payments.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.ports.PaymentRepository;
import com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge;
import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
final class R2dbcPaymentAdapter implements PaymentRepository {
	private final R2dbcPaymentRepository data;
	private final R2dbcCardOutcomeRepository cards;

	R2dbcPaymentAdapter(R2dbcPaymentRepository data, R2dbcCardOutcomeRepository cards) {
		this.data = data;
		this.cards = cards;
	}

	@Override
	public Mono<Boolean> insert(Payment payment) {
		return data.create(
			payment.id(),
			payment.userId(),
			payment.method().name(),
			payment.direction().name(),
			payment.amount(),
			payment.description(),
			payment.status().name(),
			payment.createdAt(),
			payment.pix() != null,
			payment.pix() == null ? null : payment.pix().senderId()
		).map(count -> count == 1);
	}

	@Override
	public Mono<Payment> get(UUID id) {
		return data.findById(id).map(PaymentRow::toDomain);
	}

	@Override
	public Mono<Payment> lock(UUID id) {
		return data.lock(id).map(PaymentRow::toDomain);
	}

	@Override
	public Mono<Payment> lockByIntent(String intent) {
		return data.lockByIntent(intent).map(PaymentRow::toDomain);
	}

	@Override
	public Mono<Boolean> selectCardOutcome(UUID userId, boolean randomized) {
		return cards.initialize(userId).then(cards.lock(userId)).flatMap(card -> {
			Boolean next = card.nextSuccess();
			boolean selected = next == null ? randomized : next;

			return cards.setNext(userId, next == null ? !selected : null).thenReturn(selected);
		});
	}

	@Override
	public Mono<Payment> storeCardOutcome(UUID id, boolean expected) {
		return data.storeCardOutcome(id, expected).map(PaymentRow::toDomain);
	}

	@Override
	public Mono<Void> storeInstructions(UUID id, PixCharge pix) {
		return data.storeInstructions(
			id,
			pix.copyPaste(),
			pix.qrCodeUrl(),
			pix.expiresAt()
		);
	}

	@Override
	public Flux<UUID> expiredPix(int limit) {
		return data.expiredPix(limit);
	}

	@Override
	public Mono<Claim> claim(Duration lease) {
		UUID token = UUID.randomUUID();

		return data.claim(token, Instant.now().plus(lease))
			.map(row -> new Claim(row.toDomain(), token, row.attempts()));
	}

	@Override
	public Mono<Payment> update(
		Payment payment,
		Payment.Status status,
		ActualPaymentMethod actualMethod,
		String intent,
		String session,
		String action,
		long refunded
	) {
		return data.changeStatus(
			payment.id(),
			payment.version(),
			status.name(),
			ActualPaymentMethod.codeOf(actualMethod),
			intent,
			session,
			action,
			refunded
		).map(PaymentRow::toDomain).switchIfEmpty(Mono.error(new IllegalStateException("PAYMENT_VERSION_CONFLICT")));
	}

	@Override
	public Mono<Void> retry(Claim claim, Duration delay) {
		return data.retry(claim.payment().id(), claim.token(), Instant.now().plus(delay));
	}

	@Override
	public Mono<Boolean> registerEvent(String event, UUID payment) {
		return data.registerEvent(event, payment).map(count -> count == 1);
	}

	@Override
	public Flux<Payment> findUnfinishedByUser(UUID userId) {
		return data.unfinished(userId).map(PaymentRow::toDomain);
	}

	@Override
	public Mono<Void> deleteByUser(UUID userId) {
		return data.forgetSender(userId).then(data.deleteByUserId(userId)).then(cards.deleteById(userId));
	}
}
