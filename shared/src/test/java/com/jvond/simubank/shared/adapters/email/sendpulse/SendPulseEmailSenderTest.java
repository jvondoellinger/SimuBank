package com.jvond.simubank.shared.adapters.email.sendpulse;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;
import com.jvond.simubank.shared.configs.*;
import com.jvond.simubank.shared.email.EmailMessage;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import jakarta.mail.Part;
import jakarta.mail.Multipart;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mail.javamail.JavaMailSender;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.*;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;
import reactor.core.scheduler.*;
import reactor.test.StepVerifier;
import java.net.URI;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SendPulseEmailSenderTest {
    private static final String PASSWORD = "private-test-smtp-password";
    private static final String RECIPIENT = "private-recipient@example.invalid";
    private GreenMail smtp;
    private AnnotationConfigApplicationContext context;

    @BeforeEach
    void setup() {
        smtp = new GreenMail(new ServerSetup(0, "127.0.0.1", ServerSetup.PROTOCOL_SMTP));
        smtp.setUser("smtp@example.invalid", "private-smtp-user", PASSWORD);
        smtp.start();
    }

    @AfterEach
    void stop() {
        if (context != null) {
            context.close();
        }
        smtp.stop();
    }

    private SendPulseEmailSender adapter(String password, String security) {
        context = new AnnotationConfigApplicationContext();
        context.getEnvironment()
            .getPropertySources()
            .addFirst(new MapPropertySource("test-settings", Map.of("shared.email.sendpulse.host", "127.0.0.1",
                "shared.email.sendpulse.port", smtp.getSmtp().getPort(), "shared.email.sendpulse.username",
                "private-smtp-user", "shared.email.sendpulse.password", password, "shared.email.sendpulse.sender",
                "private-sender@example.invalid", "shared.email.sendpulse.security", security,
                "shared.email.sendpulse.socket-timeout", "1s", "shared.email.sendpulse.delivery-timeout", "5s")));
        context.register(SendPulseConfiguration.class);
        context.refresh();
        return new SendPulseEmailSender(context.getBean(SendPulseProperties.class),
            context.getBean(JavaMailSender.class), context.getBean("sendPulseMailScheduler", Scheduler.class));
    }

    @Test
    void sendsAuthenticatedUtf8PlainTextAndEscapedHtmlWithTheVerificationLink() throws Exception {
        var sender = adapter(PASSWORD, "NONE");
        StepVerifier.create(sender.send(message())).verifyComplete();
        assertTrue(smtp.waitForIncomingEmail(2000, 1));
        var received = smtp.getReceivedMessages()[0];
        assertEquals("Private notice — confirmação", received.getSubject());
        assertEquals(RECIPIENT, received.getAllRecipients()[0].toString());
        assertEquals("private-sender@example.invalid", received.getFrom()[0].toString());
        String text = content(received, "text/plain");
        String html = content(received, "text/html");
        assertTrue(text.contains("Private content 01234567 <script>"));
        assertTrue(text.contains("https://app.example.invalid/confirm?code=01234567&source=email"));
        assertTrue(html.contains("&lt;script&gt;"));
        assertFalse(html.contains("<script>"));
        assertTrue(html.contains("code=01234567&amp;source=email"));
        assertFalse(text.contains(PASSWORD));
        assertFalse(html.contains(PASSWORD));
    }

    @Test
    void supportsMessagesFromOtherModulesWithoutAnAction() throws Exception {
        StepVerifier
            .create(adapter(PASSWORD, "NONE")
                .send(new EmailMessage(RECIPIENT, "Payment received", "Your payment was received.")))
            .verifyComplete();
        var received = smtp.getReceivedMessages()[0];
        assertEquals("Your payment was received.", content(received, "text/plain"));
        assertFalse(content(received, "text/html").contains("<a "));
    }

    @Test
    void authenticationFailureIsSanitizedAndDoesNotLogSensitiveData() {
        var appender = new CapturingAppender();
        appender.start();
        var logger = (Logger) LogManager.getLogger(SendPulseEmailSender.class);
        logger.addAppender(appender);
        try {
            StepVerifier.create(adapter("incorrect-private-password", "NONE").send(message()))
                .expectErrorSatisfies(error -> {
                    assertInstanceOf(EmailDeliveryException.class, error);
                    assertNull(error.getCause());
                    assertEquals("Could not send the email.", error.getMessage());
                })
                .verify();
            String logs = appender.events.toString();
            assertTrue(logs.contains("outcome=started"));
            assertTrue(logs.contains("outcome=failed"));
            assertFalse(logs.contains("outcome=accepted"));
            for (String secret : List.of(PASSWORD, "incorrect-private-password", "private-smtp-user", RECIPIENT,
                "01234567", "app.example.invalid")) {
                assertFalse(logs.contains(secret));
            }
        } finally {
            logger.removeAppender(appender);
            appender.stop();
        }
    }

    @Test
    void tlsFailureDoesNotFallBackToPlaintext() {
        StepVerifier.create(adapter(PASSWORD, "TLS").send(message())).expectErrorSatisfies(error -> {
            assertInstanceOf(EmailDeliveryException.class, error);
            assertNull(error.getCause());
        }).verify();
        assertEquals(0, smtp.getReceivedMessages().length);
    }

    @Test
    void blockingSendIsLazyAndRunsOutsideReactiveThreads() {
        var mail = mock(JavaMailSender.class);
        when(mail.createMimeMessage())
            .thenReturn(new jakarta.mail.internet.MimeMessage(jakarta.mail.Session.getInstance(new Properties())));
        var thread = new AtomicReference<String>();
        doAnswer(call -> {
            assertFalse(Schedulers.isInNonBlockingThread());
            thread.set(Thread.currentThread().getName());
            return null;
        }).when(mail).send(any(jakarta.mail.internet.MimeMessage.class));
        var settings = settings(Duration.ofSeconds(5));
        var scheduler = Schedulers.newBoundedElastic(1, 8, "sendpulse-unit");
        try {
            var result = new SendPulseEmailSender(settings, mail, scheduler).send(message());
            verifyNoInteractions(mail);
            StepVerifier.create(result.subscribeOn(Schedulers.parallel())).verifyComplete();
            assertTrue(thread.get().startsWith("sendpulse-unit"));
        } finally {
            scheduler.dispose();
        }
    }

    @Test
    void cancellingQueuedDeliveryDoesNotSendTheMessage() throws Exception {
        var scheduler = Schedulers.newBoundedElastic(1, 8, "sendpulse-queue");
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var mail = mock(JavaMailSender.class);
        try {
            scheduler.schedule(() -> {
                entered.countDown();
                try {
                    release.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            StepVerifier
                .create(new SendPulseEmailSender(settings(Duration.ofSeconds(5)), mail, scheduler).send(message()))
                .thenCancel()
                .verify();
            release.countDown();
            var drained = new CountDownLatch(1);
            scheduler.schedule(drained::countDown);
            assertTrue(drained.await(2, TimeUnit.SECONDS));
            verifyNoInteractions(mail);
        } finally {
            release.countDown();
            scheduler.dispose();
        }
    }

    @Test
    void deliveryTimeoutIsSanitized() {
        var scheduler = Schedulers.newBoundedElastic(1, 8, "sendpulse-timeout");
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try {
            scheduler.schedule(() -> {
                entered.countDown();
                try {
                    release.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            StepVerifier.create(
                new SendPulseEmailSender(settings(Duration.ofMillis(50)), mock(JavaMailSender.class), scheduler)
                    .send(message()))
                .expectErrorSatisfies(error -> {
                    assertInstanceOf(EmailDeliveryException.class, error);
                    assertNull(error.getCause());
                })
                .verify();
        } catch (InterruptedException interrupted) {
            throw new AssertionError(interrupted);
        } finally {
            release.countDown();
            scheduler.dispose();
        }
    }

    private SendPulseProperties settings(Duration timeout) {
        return new SendPulseProperties("127.0.0.1", 587, "test-user", PASSWORD, "sender@example.invalid",
            SendPulseProperties.Security.NONE, Duration.ofSeconds(1), timeout, 1, 8);
    }

    private EmailMessage message() {
        return new EmailMessage(RECIPIENT, "Private notice — confirmação", "Private content 01234567 <script>",
            URI.create("https://app.example.invalid"), "Confirm <email>",
            URI.create("https://app.example.invalid/confirm?code=01234567&source=email"));
    }

    private static String content(Part part, String type) throws Exception {
        if (part.isMimeType(type)) {
            return (String) part.getContent();
        }
        if (part.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                String value = content(multipart.getBodyPart(i), type);
                if (!value.isEmpty()) {
                    return value;
                }
            }
        }
        return "";
    }

    private static final class CapturingAppender extends AbstractAppender {
        final List<String> events = new CopyOnWriteArrayList<>();

        CapturingAppender() {
            super("sendpulse-test", null, PatternLayout.createDefaultLayout(), false, Property.EMPTY_ARRAY);
        }

        @Override
        public void append(LogEvent event) {
            events.add(event.getMessage().getFormattedMessage());
        }
    }
}
