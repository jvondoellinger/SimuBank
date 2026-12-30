package com.jvond.simubank.apis.payments.adapters.persistence;

import com.jvond.simubank.shared.payments.ActualPaymentMethod;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table(name = "payments", schema = "simubank")
record PaymentRow(
    @Id UUID id,
    UUID userId,
    Payment.Method method,
    Payment.Direction direction,
    long amount,
    String description,
    Payment.Status status,
    Boolean expectedSuccess,
    String actualMethod,
    String intentId,
    String sessionId,
    String actionUrl,
    long refundedAmount,
    long version,
    Instant createdAt,
    Instant updatedAt,
    int attempts) {
    Payment toDomain() {
        return new Payment(id, userId, method, direction, amount, description, status, expectedSuccess,
            ActualPaymentMethod.fromNullable(actualMethod), intentId, sessionId, actionUrl, refundedAmount,
            version, createdAt, updatedAt);
    }

    @Override
    public String toString() {
        return "PaymentRow[redacted]";
    }
}
