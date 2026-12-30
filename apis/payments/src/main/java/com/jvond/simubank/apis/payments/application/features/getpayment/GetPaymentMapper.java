package com.jvond.simubank.apis.payments.application.features.getpayment;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.money.Money;
import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import java.util.UUID;

final class GetPaymentMapper {
    private GetPaymentMapper() {}
    static GetPaymentQuery toQuery(UUID userId, UUID id) {
        return new GetPaymentQuery(userId, id);
    }
    static GetPaymentResponse toResponse(Payment result) {
        return new GetPaymentResponse(
                result.id(),
                result.method(),
                ActualPaymentMethod.codeOf(result.actualMethod()),
                result.direction(),
                result.amount(),
                result.description(),
                result.status(),
                result.actionUrl(),
                result.refundedAmount(),
                result.createdAt(),
                result.updatedAt(),
                Money.BRL);
    }
}
