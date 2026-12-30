package com.jvond.simubank.apis.payments.domain.aggregates;

import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import java.time.Instant;
import java.util.UUID;
import java.util.Objects;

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
    Instant updatedAt) {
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
        REFUND_PENDING,
        PARTIALLY_REFUNDED,
        REFUNDED,
        DISPUTED,
        REVIEW_REQUIRED;

        public boolean awaitingSettlement() {
            return this == PENDING || this == REQUIRES_ACTION || this == PROCESSING;
        }
    }

    public Payment {
        Objects.requireNonNull(id);
        Objects.requireNonNull(userId);
        Objects.requireNonNull(method);
        Objects.requireNonNull(direction);
        Objects.requireNonNull(status);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(updatedAt);
        if (amount <= 0 || refundedAmount < 0 || refundedAmount > amount || version < 0 || description == null
            || description.isBlank() || description.length() > 140
            || description.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("INVALID_PAYMENT");
        description = description.strip();
    }

    public boolean matches(
        UUID owner,
        Method requested,
        Direction requestedDirection,
        long requestedAmount,
        String requestedDescription) {
        return userId.equals(owner) && method == requested && direction == requestedDirection
            && amount == requestedAmount && description.equals(requestedDescription.strip());
    }

    @Override
    public String toString() {
        return "Payment[id=" + id + ",status=" + status + "]";
    }
}
