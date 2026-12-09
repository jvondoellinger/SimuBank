package com.jvond.simubank.apis.users.adapters.mail;
import com.jvond.simubank.apis.users.domain.exceptions.EmailDeliveryException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.junit.jupiter.api.Test;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;
import java.util.UUID;
import static org.mockito.Mockito.*;
class SmtpUserEmailSenderTest {
    @Test void mailFailureIsPropagatedAsDeliveryFailure() {
        var sender=mock(JavaMailSender.class);
        doThrow(new MailSendException("SMTP unavailable")).when(sender).send(any(SimpleMailMessage.class));
        var adapter=new SmtpUserEmailSender(sender,Schedulers.immediate(),"no-reply@simubank.local","http://localhost:8080");
        StepVerifier.create(adapter.sendVerification(UUID.randomUUID(),new Email("one@example.com"),"01234567"))
            .expectError(EmailDeliveryException.class).verify();
    }
}
