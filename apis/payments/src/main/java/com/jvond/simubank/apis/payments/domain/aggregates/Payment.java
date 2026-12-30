package com.jvond.simubank.apis.payments.domain.aggregates;

import com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge;
import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Payment(
	UUID id,
	UUID userId,
	Method method,
	Direction direction,
	long amount,
	String description,
	Status status,
	Boolean expectedSuccess,
	ActualPaymentMethod actualMethod,
	String intentId,
	String sessionId,
	String actionUrl,
	long refundedAmount,
	long version,
	Instant createdAt,
	Instant updatedAt,
	PixCharge pix
) {

	public Payment(
		UUID id,
		UUID userId,
		Method method,
		Direction direction,
		long amount,
		String description,
		Status status,
		Boolean expectedSuccess,
		ActualPaymentMethod actualMethod,
		String intentId,
		String sessionId,
		String actionUrl,
		long refundedAmount,
		long version,
		Instant createdAt,
		Instant updatedAt
	) {
		this(
			id,
			userId,
			method,
			direction,
			amount,
			description,
			status,
			expectedSuccess,
			actualMethod,
			intentId,
			sessionId,
			actionUrl,
			refundedAmount,
			version,
			createdAt,
			updatedAt,
			null
		);
	}

	public enum Method {
		CARD, CREDIT_CARD, DEBIT_CARD, PIX, BOLETO, APPLE_PAY, GOOGLE_PAY, DYNAMIC_CHECKOUT;

		public boolean simulatedCard() {
			return this == CARD || this == CREDIT_CARD || this == DEBIT_CARD;
		}
	}

	public enum Direction {
		DEPOSIT, PURCHASE
	}

	public enum Status {
		PENDING,
		REQUIRES_ACTION,
		PROCESSING,
		SUCCEEDED,
		FAILED,
		CANCELED,
		EXPIRED,
		REFUND_PENDING,
		PARTIALLY_REFUNDED,
		REFUNDED,
		DISPUTED,
		REVIEW_REQUIRED;

		public boolean awaitingSettlement() {
			return this == PENDING || this == REQUIRES_ACTION || this == PROCESSING;
		}
	}

	public boolean hasInstructions() {
		return pix != null && status == Status.REQUIRES_ACTION && !pix.expired(Instant.now());
	}

	public Payment {
		if (pix != null && (method != Method.PIX || direction != Direction.DEPOSIT || userId.equals(pix.senderId()))) {
			throw new IllegalArgumentException("INVALID_PIX_CHARGE");
		}

		Objects.requireNonNull(id);
		Objects.requireNonNull(userId);
		Objects.requireNonNull(method);
		Objects.requireNonNull(direction);
		Objects.requireNonNull(status);
		Objects.requireNonNull(createdAt);
		Objects.requireNonNull(updatedAt);

		if (amount <= 0 || refundedAmount < 0 || refundedAmount > amount || version < 0 || description == null
			|| description.isBlank() || description.length() > 140 || description.chars()
				.anyMatch(Character::isISOControl)) {
			throw new IllegalArgumentException("INVALID_PAYMENT");
		}

		description = description.strip();
	}

	public boolean matches(
		UUID owner,
		Method requested,
		Direction requestedDirection,
		long requestedAmount,
		String requestedDescription
	) {
		return userId.equals(owner) && method == requested && direction == requestedDirection
			&& amount == requestedAmount && description.equals(requestedDescription.strip());
	}

	@Override
	public String toString() {
		return "Payment[id=" + id + ",status=" + status + "]";
	}
}
