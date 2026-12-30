package com.jvond.simubank.apis.clients.application.features.requestclientchange;

import java.util.UUID;
import com.jvond.simubank.apis.clients.domain.valueobjects.ClientChange;
final class RequestClientChangeMapper {
    private RequestClientChangeMapper() {
    }

    static RequestClientChangeCommand toCommand(UUID userId, RequestClientChangeRequest request) {
        return new RequestClientChangeCommand(userId,
            new ClientChange(request.fullName(), request.birthDate(), request.address()));
    }

    static RequestClientChangeResponse toResponse(UUID result) {
        return new RequestClientChangeResponse(result);
    }
}
