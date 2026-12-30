package com.jvond.simubank.shared.adapters.passwords.argon2;

import com.jvond.simubank.shared.configs.PasswordHashingProperties;
import com.jvond.simubank.shared.exceptions.PasswordHashingException;
import org.junit.jupiter.api.*;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import reactor.core.scheduler.*;
import reactor.test.StepVerifier;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.apache.logging.log4j.*;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;
import static org.junit.jupiter.api.Assertions.*;

class Argon2idPasswordHasherTest {
    private static final String PEPPER = Base64.getEncoder().encodeToString(new byte[32]);
    private Scheduler scheduler;

    @BeforeEach
    void setup() {
        scheduler = Schedulers.newBoundedElastic(1, 16, "hash-test");
    }

    @AfterEach
    void cleanup() {
        scheduler.dispose();
    }

    private PasswordHashingProperties properties(String pepper, int memory, int iterations) {
        return new PasswordHashingProperties(pepper, memory, iterations, 1, 16, 32, 1, 16, 65536, 4, 2);
    }

    private Argon2idPasswordHasher hasher() {
        return new Argon2idPasswordHasher(properties(PEPPER, 19456, 2), scheduler);
    }

    @Test
    void samePasswordGetsDifferentSaltsAndBothHashesVerify() {
        var hasher = hasher();
        char[] password = "Password with spaces and ünicode 🔑".toCharArray();
        char[] original = password.clone();
        String first = hasher.hash(password).block();
        String second = hasher.hash(password).block();
        assertNotEquals(first, second);
        assertTrue(first.startsWith(Argon2idPasswordHasher.SCHEME + "$argon2id$v=19$m=19456,t=2,p=1$"));
        assertNotEquals(first.split("\\$")[4], second.split("\\$")[4]);
        assertTrue(hasher.matches(password, first).block());
        assertTrue(hasher.matches(password, second).block());
        assertFalse(hasher.matches("wrong password".toCharArray(), first).block());
        assertArrayEquals(original, password);
        assertFalse(first.contains(new String(password)));
        assertFalse(first.contains(PEPPER));
        Arrays.fill(password, '\0');
        Arrays.fill(original, '\0');
    }

    @Test
    void changedPepperCannotVerifyTheHash() {
        String encoded = hasher().hash("Private password".toCharArray()).block();
        byte[] alternate = new byte[32];
        Arrays.fill(alternate, (byte) 7);
        var other = new Argon2idPasswordHasher(properties(Base64.getEncoder().encodeToString(alternate), 19456, 2),
            scheduler);
        assertFalse(other.matches("Private password".toCharArray(), encoded).block());
    }

    @Test
    void encodedOutputInteroperatesWithSpringArgon2idUsingTheDocumentedPepperPrehash() throws Exception {
        String password = "Private password";
        String encoded = hasher().hash(password.toCharArray()).block();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(Base64.getDecoder().decode(PEPPER), "HmacSHA256"));
        String prehash = Base64.getEncoder()
            .encodeToString(mac.doFinal(password.getBytes(StandardCharsets.UTF_8)));
        assertTrue(new Argon2PasswordEncoder(16, 32, 1, 19456, 2).matches(prehash,
            encoded.substring(Argon2idPasswordHasher.SCHEME.length())));
    }

    @Test
    void parameterChangesStillVerifyHashesWithinConfiguredVerificationLimits() {
        String encoded = new Argon2idPasswordHasher(properties(PEPPER, 19456, 2), scheduler)
            .hash("Private password".toCharArray())
            .block();
        var lowerCost = new Argon2idPasswordHasher(properties(PEPPER, 12288, 3), scheduler);
        assertTrue(lowerCost.matches("Private password".toCharArray(), encoded).block());
        assertTrue(lowerCost.hash("Private password".toCharArray()).block().contains("m=12288,t=3,p=1"));
    }

    @Test
    void malformedUnknownAndExcessiveCostHashesAreRejectedBeforeArgon2Allocation() {
        var hasher = hasher();
        String encoded = hasher.hash("Private password".toCharArray()).block();
        for (String invalid : List.of("", "secret malformed hash",
            encoded.substring(Argon2idPasswordHasher.SCHEME.length()), encoded.replace("m=19456", "m=999999"),
            encoded.replace("t=2", "t=99"), encoded.replace("p=1", "p=9"), encoded.replace("v=19", "v=16"),
            encoded.replace("$argon2id$", "$argon2i$"), "x".repeat(513))) {
            StepVerifier.create(hasher.matches("Private password".toCharArray(), invalid))
                .expectNext(false)
                .verifyComplete();
        }
        StepVerifier.create(hasher.matches("Private password".toCharArray(), null))
            .expectNext(false)
            .verifyComplete();
    }

    @Test
    void hashingRunsOutsideReactiveEventThreads() {
        var worker = new AtomicReference<String>();
        Scheduler eventLoop = Schedulers.newSingle("event-test");
        try {
            StepVerifier.create(hasher().hash("Private password".toCharArray()).doOnNext(value -> {
                assertFalse(Schedulers.isInNonBlockingThread());
                worker.set(Thread.currentThread().getName());
            }).subscribeOn(eventLoop)).expectNextCount(1).verifyComplete();
        } finally {
            eventLoop.dispose();
        }
        assertTrue(worker.get().startsWith("hash-test"));
    }

    @Test
    void invalidUnicodeFailsWithoutLeakingThePasswordInErrors() {
        StepVerifier.create(hasher().hash(new char[]{'x', '\uD800'})).expectErrorSatisfies(error -> {
            assertInstanceOf(PasswordHashingException.class, error);
            assertNull(error.getCause());
            assertEquals("Could not process the password hash.", error.getMessage());
        }).verify();
    }

    @Test
    void passwordsPepperAndEncodedHashesNeverAppearInLogs() {
        var appender = new CapturingAppender();
        appender.start();
        var logger = (org.apache.logging.log4j.core.Logger) LogManager.getLogger(Argon2idPasswordHasher.class);
        logger.addAppender(appender);
        try {
            String encoded = hasher().hash("Secret-password-for-log-test".toCharArray()).block();
            assertFalse(hasher().matches("Wrong-secret-password".toCharArray(), encoded).block());
            String logs = appender.events.toString();
            assertTrue(logs.contains("outcome=started"));
            assertTrue(logs.contains("outcome=not_matched"));
            assertFalse(logs.contains("Secret-password-for-log-test"));
            assertFalse(logs.contains("Wrong-secret-password"));
            assertFalse(logs.contains(PEPPER));
            assertFalse(logs.contains(encoded));
        } finally {
            logger.removeAppender(appender);
            appender.stop();
        }
    }

    private static class CapturingAppender extends AbstractAppender {
        private final List<String> events = new CopyOnWriteArrayList<>();

        CapturingAppender() {
            super("password-test", null, PatternLayout.createDefaultLayout(), false, Property.EMPTY_ARRAY);
        }

        @Override
        public void append(LogEvent event) {
            events.add(event.getMessage().getFormattedMessage());
        }
    }
}
