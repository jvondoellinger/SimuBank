package com.jvond.simubank;

import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(properties = {
        "users.verification.secret=test-verification-secret-with-at-least-32-characters",
        "users.verification.public-base-url=http://localhost:8080",
        "shared.email.simplemail.endpoint=http://localhost:1/test-only",
        "shared.email.simplemail.api-key=test-only-api-key",
        "shared.email.simplemail.sender=sender@example.invalid"
})
class SimubankApplicationTests {
    private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4")
            .withDatabaseName("simubank_application_test");

    @DynamicPropertySource
    static void mysqlProperties(DynamicPropertyRegistry properties) {
        MYSQL.start();
        properties.add("spring.datasource.url", MYSQL::getJdbcUrl);
        properties.add("spring.datasource.username", MYSQL::getUsername);
        properties.add("spring.datasource.password", MYSQL::getPassword);
    }

    @AfterAll
    static void stopMySql() {
        MYSQL.stop();
    }

    @Autowired
    private UserRepository users;

	@Test
	void contextLoads() {
        assertNotNull(users);
        assertEquals("org.apache.logging.slf4j.Log4jLoggerFactory", LoggerFactory.getILoggerFactory().getClass().getName());
	}

}
