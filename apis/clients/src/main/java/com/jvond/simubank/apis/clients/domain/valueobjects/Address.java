package com.jvond.simubank.apis.clients.domain.valueobjects;

import java.util.Locale;
import java.util.Set;

public record Address(
    String postalCode,
    String street,
    String number,
    String complement,
    String neighborhood,
    String city,
    String state) {

    private static final Set<String> STATES = Set.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA",
        "MT", "MS", "MG", "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

    public Address {
        if (postalCode == null || !postalCode.matches("[0-9]{5}-?[0-9]{3}"))
            throw new IllegalArgumentException("INVALID_POSTAL_CODE");
        postalCode = postalCode.replace("-", "");
        street = required(street, 160);
        number = required(number, 30);
        complement = complement == null || complement.isBlank() ? "" : required(complement, 100);
        neighborhood = required(neighborhood, 100);
        city = required(city, 100);
        state = required(state, 2).toUpperCase(Locale.ROOT);
        if (!STATES.contains(state))
            throw new IllegalArgumentException("INVALID_ADDRESS_STATE");
    }

    private static String required(String value, int max) {
        if (value == null || value.isBlank() || value.strip().length() > max
            || value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("INVALID_ADDRESS");
        }
        return value.strip();
    }

    @Override
    public String toString() {
        return "Address[redacted]";
    }
}
