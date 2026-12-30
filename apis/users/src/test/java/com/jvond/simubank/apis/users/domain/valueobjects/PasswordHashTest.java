package com.jvond.simubank.apis.users.domain.valueobjects;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PasswordHashTest {
    @Test
    void hidesEncodedValueAndRejectsInvalidRepresentations() {
        assertEquals("PasswordHash[redacted]", new PasswordHash("private-test-hash").toString());
        for (String value : new String[]{null, " ", "hash\nvalue", "x".repeat(513)}) {
            assertThrows(InvalidUserDataException.class, () -> new PasswordHash(value));
        }
    }
}
