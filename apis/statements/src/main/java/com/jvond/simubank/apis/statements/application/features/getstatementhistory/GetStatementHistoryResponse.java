package com.jvond.simubank.apis.statements.application.features.getstatementhistory;

import com.jvond.simubank.apis.statements.domain.StatementEntry.Category;
import com.jvond.simubank.shared.payments.PaymentStatus;
import java.time.Instant;

public record GetStatementHistoryResponse(
        Category category,
        long version,
        PaymentStatus status,
        long refundedAmount,
        Instant occurredAt) {
}
