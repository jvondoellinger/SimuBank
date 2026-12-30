package com.jvond.simubank.apis.statements.adapters;

import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import com.jvond.simubank.shared.payments.PaymentMethod;
import com.jvond.simubank.shared.payments.PaymentDirection;
import com.jvond.simubank.shared.payments.PaymentStatus;

import com.jvond.simubank.apis.statements.domain.StatementEntry;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.relational.core.mapping.Table;

@Table(name = "statement_entries", schema = "simubank")
record StatementRow(
    UUID userId,
    UUID referenceId,
    StatementEntry.Category category,
    PaymentMethod method,
    String actualMethod,
    PaymentDirection direction,
    long amount,
    long refundedAmount,
    PaymentStatus status,
    String description,
    long version,
    Instant createdAt,
    Instant updatedAt) {
    StatementEntry toDomain() {
        return new StatementEntry(userId, referenceId, category, method,
            ActualPaymentMethod.fromNullable(actualMethod), direction, amount, refundedAmount, status, description,
            version, createdAt, updatedAt);
    }

    @Override
    public String toString() {
        return "StatementRow[redacted]";
    }
}
