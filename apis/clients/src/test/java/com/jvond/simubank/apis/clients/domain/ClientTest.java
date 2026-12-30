package com.jvond.simubank.apis.clients.domain;

import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.domain.valueobjects.*;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ClientTest {
    private final Address address = new Address("01001-000", "Praça da Sé", "100", null, "Sé", "São Paulo", "sp");

    @Test
    void rejectsInvalidCpfAndNormalizesValidCpf() {
        assertEquals("52998224725", new Cpf("529.982.247-25").value());
        assertEquals("***.***.***-25", new Cpf("52998224725").masked());
        assertThrows(IllegalArgumentException.class, () -> new Cpf("11111111111"));
        assertThrows(IllegalArgumentException.class, () -> new Cpf("52998224726"));
    }

    @Test
    void verifiesAdultAtRegistration() {
        LocalDate today = LocalDate.of(2026, 12, 23);
        Client adult = client(today.minusYears(18));
        adult.validateAge(today);
        assertThrows(IllegalArgumentException.class,
            () -> client(today.minusYears(18).plusDays(1)).validateAge(today));
    }

    @Test
    void normalizesBrazilianAddressAndRejectsInvalidState() {
        assertEquals("01001000", address.postalCode());
        assertEquals("SP", address.state());
        assertThrows(IllegalArgumentException.class,
            () -> new Address("01001000", "Street", "1", null, "District", "City", "XX"));
    }

    private Client client(LocalDate dob) {
        return new Client(UUID.randomUUID(), UUID.randomUUID(), new Cpf("52998224725"), "Example Client", dob,
            address);
    }
}
