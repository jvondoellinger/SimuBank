package com.jvond.simubank.shared.adapters.email.simplemail;

import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import com.jvond.simubank.shared.email.EmailMessage;
import com.jvond.simubank.shared.configs.SimpleMailProperties;
import com.sun.net.httpserver.HttpServer;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.*;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.test.StepVerifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

class SimpleMailEmailSenderTest {
    private HttpServer server;
    private final AtomicInteger responseStatus=new AtomicInteger(202);
    private final AtomicReference<String> requestBody=new AtomicReference<>();
    private final AtomicReference<String> token=new AtomicReference<>();
    private final AtomicReference<String> method=new AtomicReference<>();
    private URI endpoint;
    private static final String API_KEY="fake-private-token-for-tests";
    private static final String SENDER="private-sender@example.invalid";
    private static final String RECIPIENT="private-recipient@example.invalid";
    @BeforeEach void setup() throws Exception {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/send",exchange -> {
            method.set(exchange.getRequestMethod());
            token.set(exchange.getRequestHeaders().getFirst("token"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            byte[] response="sensitive-provider-response".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(responseStatus.get(),response.length);
            exchange.getResponseBody().write(response);exchange.close();
        });
        server.start();endpoint=URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/send");
    }
    @AfterEach void stop() { server.stop(0); }
    private SimpleMailEmailSender adapter(URI url,String key) {
        return new SimpleMailEmailSender(WebClient.builder(),new SimpleMailProperties(url,key,SENDER,false,Duration.ofSeconds(3)));
    }
    @Test void sendsDocumentedJsonAndTokenHeaderWithoutEmbeddingCredentialsInPayload() {
        StepVerifier.create(adapter(endpoint,API_KEY).send(message())).verifyComplete();
        assertEquals("POST",method.get());assertEquals(API_KEY,token.get());
        String body=requestBody.get();
        assertEquals(SENDER,JsonPath.read(body,"$.sender"));assertEquals(RECIPIENT,JsonPath.read(body,"$.recipient"));
        assertEquals(false,JsonPath.read(body,"$.dev_mode"));
        assertEquals("https://private-app.example.invalid/confirm?reference=01234567",JsonPath.read(body,"$.variables.cta_url"));
        assertTrue(((String)JsonPath.read(body,"$.variables.body_text")).contains("01234567"));
        assertFalse(body.contains(API_KEY));
    }
    @Test void providerFailureDoesNotExposeResponseOrSensitiveDataInErrorsOrLogs() {
        responseStatus.set(401);
        var appender=new CapturingAppender();appender.start();
        Logger logger=(Logger)LogManager.getLogger(SimpleMailEmailSender.class);var previousLevel=logger.getLevel();logger.setLevel(org.apache.logging.log4j.Level.INFO);logger.addAppender(appender);
        try {
            StepVerifier.create(adapter(endpoint,API_KEY).send(message()))
                .expectErrorSatisfies(error -> { assertInstanceOf(EmailDeliveryException.class,error);assertNull(error.getCause());
                    assertEquals("Could not send the email.",error.getMessage()); }).verify();
            String logs=appender.events.toString();
            assertTrue(logs.contains("outcome=started"));assertTrue(logs.contains("outcome=failed"));
            for(String sensitive:List.of(API_KEY,SENDER,RECIPIENT,"01234567","private-app.example.invalid","sensitive-provider-response")) {
                assertFalse(logs.contains(sensitive));
            }
        } finally { logger.removeAppender(appender);logger.setLevel(previousLevel);appender.stop(); }
    }
    @Test void refusesMissingKeyAndInsecureRemoteEndpointsWithoutPrintingTheirValues() {
        assertThrows(IllegalArgumentException.class,()->adapter(endpoint,""));
        var error=assertThrows(IllegalArgumentException.class,()->adapter(URI.create("http://private.example.invalid/send"),API_KEY));
        assertFalse(error.getMessage().contains("private.example.invalid"));
        assertThrows(IllegalArgumentException.class,()->adapter(URI.create("https://user:password@example.invalid/send"),API_KEY));
    }
    @Test void connectionFailureIsSanitized() {
        server.stop(0);
        StepVerifier.create(adapter(endpoint,API_KEY).send(message()))
            .expectErrorSatisfies(error -> { assertInstanceOf(EmailDeliveryException.class,error);assertNull(error.getCause()); }).verify();
    }
    @Test void sendsOtherModulesMessagesWithoutAnActionOrVerificationContent() {
        StepVerifier.create(adapter(endpoint,API_KEY).send(new EmailMessage(RECIPIENT,"Payment received","Your payment was received."))).verifyComplete();
        assertEquals("Payment received",JsonPath.read(requestBody.get(),"$.subject"));
        assertEquals("Your payment was received.",JsonPath.read(requestBody.get(),"$.variables.body_text"));
        assertFalse(requestBody.get().contains("cta_url"));
        assertFalse(requestBody.get().contains("verification"));
    }
    private EmailMessage message() {
        return new EmailMessage(RECIPIENT,"Private notice","Private content 01234567",URI.create("https://private-app.example.invalid"),
                "Confirm",URI.create("https://private-app.example.invalid/confirm?reference=01234567"));
    }
    private static final class CapturingAppender extends AbstractAppender {
        private final List<String> events=new CopyOnWriteArrayList<>();
        private CapturingAppender() { super("simplemail-test",null,PatternLayout.createDefaultLayout(),false,Property.EMPTY_ARRAY); }
        @Override public void append(LogEvent event) { events.add(event.getMessage().getFormattedMessage()); }
    }
}
