package com.jvond.simubank.apis.payments.application.features.createpayment;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.money.Money;
import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import java.util.UUID;

final class CreatePaymentMapper {
    private CreatePaymentMapper() {}
    static CreatePaymentCommand toCommand(UUID userId, CreatePaymentRequest request) {
        return new CreatePaymentCommand(userId, request.idempotencyKey(), request.method(), request.direction(), request.amount(), request.description());
    }
    static CreatePaymentResponse toResponse(Payment result) {
        return new CreatePaymentResponse(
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
