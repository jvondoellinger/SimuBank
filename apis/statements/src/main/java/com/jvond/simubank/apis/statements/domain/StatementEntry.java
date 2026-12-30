package com.jvond.simubank.apis.statements.domain;

import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import com.jvond.simubank.shared.payments.PaymentDirection;
import com.jvond.simubank.shared.payments.PaymentMethod;
import com.jvond.simubank.shared.payments.PaymentStatus;
import java.time.Instant;
import java.util.UUID;

public record StatementEntry(
        UUID userId,
        UUID referenceId,
        Category category,
        PaymentMethod method,
        ActualPaymentMethod actualMethod,
        PaymentDirection direction,
        long amount,
        long refundedAmount,
        PaymentStatus status,
        String description,
        long version,
        Instant createdAt,
        Instant updatedAt) {

    public enum Category {
        PAYMENT,
        TRANSFER
    }

    @Override
    public String toString() {
        return "StatementEntry[referenceId=" + referenceId + ",status=" + status + "]";
    }
}
