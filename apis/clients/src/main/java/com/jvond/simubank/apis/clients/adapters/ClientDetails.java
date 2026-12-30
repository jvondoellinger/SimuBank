package com.jvond.simubank.apis.clients.adapters;

import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import com.jvond.simubank.apis.clients.domain.valueobjects.Cpf;
import java.time.LocalDate;
import java.util.UUID;

record ClientDetails(
    UUID id,
    UUID userId,
    String cpf,
    String fullName,
    LocalDate birthDate,
    String postalCode,
    String street,
    String houseNumber,
    String complement,
    String neighborhood,
    String city,
    String state) {
    Client toDomain() {
        Address address = new Address(postalCode, street, houseNumber, complement, neighborhood, city, state);
        return new Client(id, userId, new Cpf(cpf), fullName, birthDate, address);
    }

    @Override
    public String toString() {
        return "ClientDetails[redacted]";
    }
}
