package com.jvond.simubank.apis.clients.domain.aggregates;

import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import com.jvond.simubank.apis.clients.domain.valueobjects.Cpf;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record Client(UUID id, UUID userId, Cpf cpf, String fullName, LocalDate birthDate, Address address) {
    public Client {
        Objects.requireNonNull(id);
        Objects.requireNonNull(userId);
        Objects.requireNonNull(cpf);
        Objects.requireNonNull(birthDate);
        Objects.requireNonNull(address);
        if (fullName == null || fullName.isBlank() || fullName.strip().length() > 160
            || fullName.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("INVALID_FULL_NAME");
        fullName = fullName.strip();
    }

    public void validateAge(LocalDate today) {
        if (birthDate.isAfter(today.minusYears(18))) {
            throw new IllegalArgumentException("INVALID_CLIENT_AGE");
        }
    }

    @Override
    public String toString() {
        return "Client[id=" + id + "]";
    }
}
