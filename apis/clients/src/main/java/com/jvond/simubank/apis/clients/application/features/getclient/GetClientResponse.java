package com.jvond.simubank.apis.clients.application.features.getclient;

import java.util.UUID;
import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import java.time.LocalDate;
public record GetClientResponse(UUID id, String cpf, String fullName, LocalDate birthDate, Address address) {
    @Override
    public String toString() {
        return "GetClientResponse[redacted]";
    }
}
