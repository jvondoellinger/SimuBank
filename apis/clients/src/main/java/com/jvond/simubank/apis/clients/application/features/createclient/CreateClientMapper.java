package com.jvond.simubank.apis.clients.application.features.createclient;

import java.util.UUID;
import com.jvond.simubank.apis.clients.domain.aggregates.Client;
final class CreateClientMapper {
    private CreateClientMapper() {
    }

    static CreateClientCommand toCommand(UUID userId, CreateClientRequest request) {
        return new CreateClientCommand(userId, request.cpf(), request.fullName(), request.birthDate(),
            request.address());
    }

    static CreateClientResponse toResponse(Client result) {
        return new CreateClientResponse(result.id(), result.cpf().masked(), result.fullName(), result.birthDate(),
            result.address());
    }
}
