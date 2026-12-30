package com.jvond.simubank.apis.clients.application.features.confirmclientchange;

import java.util.UUID;
final class ConfirmClientChangeMapper {
    private ConfirmClientChangeMapper() {
    }

    static ConfirmClientChangeCommand toCommand(UUID userId, UUID requestId, ConfirmClientChangeRequest request) {
        return new ConfirmClientChangeCommand(userId, requestId, request.code());
    }
}
