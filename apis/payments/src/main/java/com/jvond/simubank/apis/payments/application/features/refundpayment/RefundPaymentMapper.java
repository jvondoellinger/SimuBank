package com.jvond.simubank.apis.payments.application.features.refundpayment;

import java.util.UUID;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
final class RefundPaymentMapper {
    private RefundPaymentMapper() {}
    static RefundPaymentCommand toCommand(UUID userId, UUID id) {
        return new RefundPaymentCommand(userId, id);
    }
    static RefundPaymentResponse toResponse(Payment result) {
        return new RefundPaymentResponse(result.id(), result.method(), result.actualMethod(), result.direction(), result.amount(), result.description(), result.status(), result.actionUrl(), result.refundedAmount(), result.createdAt(), result.updatedAt(), "BRL");
    }
}
