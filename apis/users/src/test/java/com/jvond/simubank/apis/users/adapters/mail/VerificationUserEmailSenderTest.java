package com.jvond.simubank.apis.users.adapters.mail;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.email.*;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import java.net.URI;
import java.util.UUID;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class VerificationUserEmailSenderTest {
    @Test
    void composesVerificationMessageAndDelegatesLazilyToSharedPort() {
        var port = mock(EmailSender.class);
        when(port.send(any())).thenReturn(Mono.empty());
        var adapter = new VerificationUserEmailSender(port, URI.create("https://app.example.invalid"));
        UUID id = UUID.randomUUID();
        Mono<Void> result = adapter.sendVerification(id, new Email("person@example.invalid"), "01234567");
        verifyNoInteractions(port);
        StepVerifier.create(result).verifyComplete();
        var message = ArgumentCaptor.forClass(EmailMessage.class);
        verify(port).send(message.capture());
        assertEquals("person@example.invalid", message.getValue().recipient());
        assertTrue(message.getValue().body().contains("01234567"));
        assertEquals("https://app.example.invalid/users/verify?id=" + id + "&code=01234567",
            message.getValue().actionUrl().toString());
    }

    @Test
    void preservesSharedDeliveryFailureForTheFeatureToHandle() {
        var port = mock(EmailSender.class);
        var failure = new EmailDeliveryException(null);
        when(port.send(any())).thenReturn(Mono.error(failure));
        var adapter = new VerificationUserEmailSender(port, URI.create("https://app.example.invalid"));
        StepVerifier
            .create(adapter.sendVerification(UUID.randomUUID(), new Email("person@example.invalid"), "01234567"))
            .expectErrorMatches(error -> error == failure)
            .verify();
    }
}
