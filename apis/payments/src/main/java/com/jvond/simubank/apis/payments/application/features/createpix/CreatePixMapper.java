package com.jvond.simubank.apis.payments.application.features.createpix;

import java.util.UUID;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
final class CreatePixMapper {
    private CreatePixMapper() {}
    static CreatePixCommand toCommand(UUID userId, CreatePixRequest request) {
        return new CreatePixCommand(userId, request.idempotencyKey(), request.destinationAccount(), request.amount(), request.description());
    }
    static CreatePixResponse toResponse(Payment result) {
        boolean show = result.hasInstructions();
        return new CreatePixResponse(result.id(), result.method(), result.actualMethod(), result.direction(), result.amount(), result.description(), result.status(), result.pix() == null || show ? result.actionUrl() : null, result.refundedAmount(), result.createdAt(), result.updatedAt(), "BRL",
                show ? result.pix().copyPaste() : null,
                show ? result.pix().qrCodeUrl() : null,
                result.pix() == null ? null : result.pix().expiresAt());
    }
}
