package com.jvond.simubank;

import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.shared.passwords.PasswordHasher;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(properties = {"shared.password-hashing.pepper=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "users.verification.secret=test-verification-secret-with-at-least-32-characters",
        "users.verification.public-base-url=http://localhost:8080", "shared.email.sendpulse.host=127.0.0.1",
        "shared.email.sendpulse.port=1", "shared.email.sendpulse.security=NONE",
        "shared.email.sendpulse.username=test-only-user", "shared.email.sendpulse.password=test-only-password",
        "shared.email.sendpulse.sender=sender@example.invalid"})
class SimubankApplicationTests {
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("simubank_application_test");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry properties) {
        POSTGRES.start();
        properties.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        properties.add("spring.r2dbc.url", () -> "r2dbc:postgresql://" + POSTGRES.getHost() + ":"
            + POSTGRES.getMappedPort(5432) + "/" + POSTGRES.getDatabaseName());
        properties.add("spring.r2dbc.username", POSTGRES::getUsername);
        properties.add("spring.r2dbc.password", POSTGRES::getPassword);
        properties.add("spring.flyway.user", POSTGRES::getUsername);
        properties.add("spring.flyway.password", POSTGRES::getPassword);
    }

    @AfterAll
    static void stopPostgres() {
        POSTGRES.stop();
    }

    @Autowired
    private org.springframework.context.ApplicationContext context;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordHasher passwords;

    @Test
    void passwordHashingBeanUsesTheConfiguredArgon2idImplementation() {
        char[] password = "test-only-password".toCharArray();
        try {
            String encoded = passwords.hash(password).block();
            assertNotNull(encoded);
            assertEquals(true, encoded.contains("$argon2id$v=19$m=19456,t=2,p=1$"));
            assertEquals(true, passwords.matches(password, encoded).block());
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
    }

    @Test
    void contextLoads() {
        assertNotNull(users);
        assertNotNull(context.getBean(io.r2dbc.spi.ConnectionFactory.class));
        assertNotNull(context.getBean(org.springframework.transaction.ReactiveTransactionManager.class));
        assertEquals(0, context.getBeansOfType(javax.sql.DataSource.class).size());
        assertEquals(0,
            context.getBeansOfType(org.springframework.transaction.PlatformTransactionManager.class).size());
        assertEquals("org.apache.logging.slf4j.Log4jLoggerFactory",
            LoggerFactory.getILoggerFactory().getClass().getName());
    }

}
