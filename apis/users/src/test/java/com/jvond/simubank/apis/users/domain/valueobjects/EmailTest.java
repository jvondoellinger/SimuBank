package com.jvond.simubank.apis.users.domain.valueobjects;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class EmailTest {

    @Test
    void normalizationUsesTheSameIdentityAcrossCasingAndSurroundingWhitespace() {
        assertEquals(new Email("user@example.com"), new Email("  USER@Example.COM  "));
        assertEquals("user+tag@example.com", new Email("User+Tag@Example.com").value());
    }

    @Test
    void normalizationDoesNotDependOnTheMachineLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals("identity@example.com", new Email("IDENTITY@EXAMPLE.COM").value());
        } finally {
            Locale.setDefault(previous);
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "user", "user@", "@example.com", "user@example",
            "user name@example.com", "user@@example.com", "user@.example.com",
            "user@example..com", ".user@example.com", "user..name@example.com", "user@-example.com"})
    void invalidEmailAddressesAreRejected(String value) {
        assertThrows(InvalidUserDataException.class, () -> new Email(value));
    }

    @Test
    void excessivelyLongLocalPartsAreRejected() {
        assertThrows(InvalidUserDataException.class, () -> new Email("a".repeat(65) + "@example.com"));
    }
}
