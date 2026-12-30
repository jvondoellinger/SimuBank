package com.jvond.simubank.apis.clients.application.features.createclient;

import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import java.time.LocalDate;
public record CreateClientRequest(String cpf, String fullName, LocalDate birthDate, Address address) {
    @Override
    public String toString() {
        return "CreateClientRequest[redacted]";
    }
}
