package com.jvond.simubank.apis.clients.application.features.createclient;

import java.util.UUID;
import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import java.time.LocalDate;
public record CreateClientResponse(UUID id, String cpf, String fullName, LocalDate birthDate, Address address) {
    @Override
    public String toString() {
        return "CreateClientResponse[redacted]";
    }
}
