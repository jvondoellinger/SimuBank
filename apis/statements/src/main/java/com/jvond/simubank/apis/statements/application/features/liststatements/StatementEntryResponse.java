package com.jvond.simubank.apis.statements.application.features.liststatements;

import com.jvond.simubank.apis.statements.domain.StatementEntry.Category;
import com.jvond.simubank.shared.payments.PaymentDirection;
import com.jvond.simubank.shared.payments.PaymentMethod;
import com.jvond.simubank.shared.payments.PaymentStatus;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

public record StatementEntryResponse(
        UUID referenceId,
        Category category,
        PaymentMethod method,
        String actualMethod,
        PaymentDirection direction,
        long amount,
        long refundedAmount,
        PaymentStatus status,
        String description,
        Instant createdAt,
        Instant updatedAt,
        Currency currency) {
    @Override public String toString() { return "StatementEntryResponse[referenceId=" + referenceId + "]"; }
}
