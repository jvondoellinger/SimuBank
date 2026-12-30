package com.jvond.simubank.apis.users.domain.policies;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class UserPasswordPolicyTest {
    @Test
    void acceptsLengthBoundariesSpacesAndUnicodeWithoutCompositionRules() {
        assertDoesNotThrow(() -> UserPasswordPolicy.validate("a".repeat(15)));
        assertDoesNotThrow(() -> UserPasswordPolicy.validate("a".repeat(128)));
        assertDoesNotThrow(() -> UserPasswordPolicy.validate("passphrase with spaces and ç"));
    }

    @Test
    void rejectsMissingBlankTooShortTooLongAndMalformedUnicode() {
        for (String value : new String[]{null, " ".repeat(15), "a".repeat(14), "a".repeat(129),
                "a".repeat(15) + '\uD800'}) {
            assertThrows(InvalidUserDataException.class, () -> UserPasswordPolicy.validate(value));
        }
    }
}
