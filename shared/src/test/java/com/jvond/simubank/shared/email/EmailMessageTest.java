package com.jvond.simubank.shared.email;
import org.junit.jupiter.api.Test;
import java.net.URI;
import static org.junit.jupiter.api.Assertions.*;
class EmailMessageTest {
    @Test
    void stringRepresentationNeverIncludesMessageData() {
        var message = new EmailMessage("private@example.invalid", "Private subject", "Private body");
        assertEquals("EmailMessage[redacted]", message.toString());
    }

    @Test
    void rejectsHeaderInjectionIncompleteActionsAndInsecureRemoteUrls() {
        assertThrows(IllegalArgumentException.class,
            () -> new EmailMessage("private@example.invalid\r\nBcc: other@example.invalid", "Subject", "Body"));
        assertThrows(IllegalArgumentException.class,
            () -> new EmailMessage("private@example.invalid", "Subject\r\nInjected", "Body"));
        assertThrows(IllegalArgumentException.class,
            () -> new EmailMessage("private@example.invalid", "Subject", "Body", null, "Open", null));
        assertThrows(IllegalArgumentException.class, () -> new EmailMessage("private@example.invalid", "Subject",
            "Body", null, "Open", URI.create("http://remote.example.invalid")));
    }
}
