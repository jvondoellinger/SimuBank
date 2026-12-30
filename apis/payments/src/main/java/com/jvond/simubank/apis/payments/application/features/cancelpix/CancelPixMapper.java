package com.jvond.simubank.apis.payments.application.features.cancelpix;

import java.util.UUID;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
final class CancelPixMapper {
    private CancelPixMapper() {}
    static CancelPixCommand toCommand(UUID userId, UUID id) {
        return new CancelPixCommand(userId, id);
    }
    static CancelPixResponse toResponse(Payment result) {
        return new CancelPixResponse(result.id(), result.method(), result.actualMethod(), result.direction(), result.amount(), result.description(), result.status(), result.actionUrl(), result.refundedAmount(), result.createdAt(), result.updatedAt(), "BRL");
    }
}
