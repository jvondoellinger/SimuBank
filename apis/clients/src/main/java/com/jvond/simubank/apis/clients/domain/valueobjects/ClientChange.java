package com.jvond.simubank.apis.clients.domain.valueobjects;

import java.time.LocalDate;

public record ClientChange(String fullName, LocalDate birthDate, Address address) {
    @Override
    public String toString() {
        return "ClientChange[redacted]";
    }
}
