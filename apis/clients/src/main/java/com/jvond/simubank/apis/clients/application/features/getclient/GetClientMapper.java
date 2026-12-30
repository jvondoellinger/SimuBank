package com.jvond.simubank.apis.clients.application.features.getclient;

import java.util.UUID;
import com.jvond.simubank.apis.clients.domain.aggregates.Client;
final class GetClientMapper {
    private GetClientMapper() {
    }

    static GetClientQuery toQuery(UUID userId) {
        return new GetClientQuery(userId);
    }

    static GetClientResponse toResponse(Client result) {
        return new GetClientResponse(result.id(), result.cpf().masked(), result.fullName(), result.birthDate(),
            result.address());
    }
}
