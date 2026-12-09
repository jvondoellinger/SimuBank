package com.jvond.simubank;

import com.jvond.simubank.apis.users.domain.aggregates.*;
import com.jvond.simubank.apis.users.domain.ports.*;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.mysql.MySQLContainer;
import com.sun.net.httpserver.HttpServer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties={"users.verification.secret=integration-test-secret-with-at-least-32-characters",
                "shared.password-hashing.pepper=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="})
class UsersFeaturesIT {
    private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");
    private static final Queue<String> EMAIL_REQUESTS = new ConcurrentLinkedQueue<>();
    private static final HttpServer MAIL = createMailServer();
    private static HttpServer createMailServer() {
        try {
            HttpServer server=HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
            server.createContext("/send", exchange -> {
                EMAIL_REQUESTS.add(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
                exchange.sendResponseHeaders(202,-1);exchange.close();
            });
            return server;
        } catch (java.io.IOException error) { throw new IllegalStateException(error); }
    }
    @DynamicPropertySource static void configure(DynamicPropertyRegistry properties) {
        MYSQL.start(); MAIL.start();
        properties.add("spring.datasource.url", MYSQL::getJdbcUrl);
        properties.add("spring.datasource.username", MYSQL::getUsername);
        properties.add("spring.datasource.password", MYSQL::getPassword);
        properties.add("shared.email.simplemail.endpoint", () -> "http://127.0.0.1:"+MAIL.getAddress().getPort()+"/send");
        properties.add("shared.email.simplemail.api-key", () -> "test-only-api-key");
        properties.add("shared.email.simplemail.sender", () -> "sender@example.invalid");
        properties.add("users.verification.public-base-url", () -> "http://localhost:8080");
    }
    @AfterAll static void stop() { MAIL.stop(0); MYSQL.stop(); }
    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired UserDeletionRepository deletions;
    @Autowired EmailVerificationRepository verifications;
    @Autowired JdbcTemplate jdbc;
    private WebTestClient http;
    @BeforeEach void setup() throws Exception {
        jdbc.update("DELETE FROM users");
        EMAIL_REQUESTS.clear();
        http=WebTestClient.bindToServer().baseUrl("http://localhost:"+port).responseTimeout(Duration.ofSeconds(20)).build();
    }
    @Test void pendingUserReceivesEmailCodeAndOnlyConfirmationActivates() throws Exception {
        String id=create("pending@example.com");
        http.post().uri("/api/users/{id}/email-verifications",id).exchange().expectStatus().isAccepted()
                .expectBody().jsonPath("$.expiresAt").exists().jsonPath("$.code").doesNotExist();
        String code=readCode();
        assertEquals(8,code.length());
        http.get().uri("/users/verify?userId="+id+"&code="+code).exchange().expectStatus().isOk()
                .expectHeader().valueEquals("Referrer-Policy","no-referrer");
        assertEquals(UserStatus.PENDING,user(id).getStatus());
        http.post().uri("/api/users/{id}/email-verifications/confirm",id).bodyValue(Map.of("code",code)).exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.user.status").isEqualTo("ACTIVE");
        assertNotNull(verifications.findByUserId(UUID.fromString(id)).block().snapshot().consumedAt());
        http.post().uri("/api/users/{id}/email-verifications/confirm",id).bodyValue(Map.of("code",code)).exchange().expectStatus().isEqualTo(409);
    }
    @Test void emailFormConfirmsAndChangingActiveEmailRemovesAccess() throws Exception {
        String id=create("form@example.com");
        http.post().uri("/api/users/{id}/email-verifications",id).exchange().expectStatus().isAccepted();
        String code=readCode();
        http.post().uri("/users/verify").contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                .bodyValue("userId="+id+"&code="+code).exchange().expectStatus().isOk();
        assertEquals(UserStatus.ACTIVE,user(id).getStatus());
        http.put().uri("/api/users/{id}",id).bodyValue(Map.of("email","changed@example.com","displayName","Changed")).exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.user.status").isEqualTo("PENDING");
        assertFalse(user(id).canAccess());
    }
    @Test void expiredChallengeCannotActivateUser() throws Exception {
        String id=create("expired@example.com");
        http.post().uri("/api/users/{id}/email-verifications",id).exchange().expectStatus().isAccepted();
        String code=readCode();Instant expires=Instant.now().minusSeconds(1);
        jdbc.update("UPDATE user_email_verifications SET requested_at=?,expires_at=? WHERE user_id=UUID_TO_BIN(?)",
                java.sql.Timestamp.from(expires.minus(Duration.ofMinutes(15))),java.sql.Timestamp.from(expires),id);
        http.post().uri("/api/users/{id}/email-verifications/confirm",id).bodyValue(Map.of("code",code)).exchange().expectStatus().isEqualTo(410);
        assertEquals(UserStatus.PENDING,user(id).getStatus());
    }
    @Test void wrongCodesArePersistedAndCannotBypassAttemptLimit() throws Exception {
        String id=create("attempts@example.com");
        http.patch().uri("/api/users/{id}/status",id).bodyValue(Map.of("action","ACTIVATE")).exchange().expectStatus().isBadRequest();
        http.post().uri("/api/users/{id}/email-verifications",id).exchange().expectStatus().isAccepted();
        String code=readCode(); String wrong=code.equals("00000000")?"11111111":"00000000";
        for(int i=0;i<5;i++) {
            http.post().uri("/api/users/{id}/email-verifications/confirm",id).bodyValue(Map.of("code",wrong)).exchange().expectStatus().isBadRequest();
        }
        http.post().uri("/api/users/{id}/email-verifications/confirm",id).bodyValue(Map.of("code",code)).exchange().expectStatus().isEqualTo(429);
        http.post().uri("/api/users/{id}/email-verifications",id).exchange().expectStatus().isEqualTo(429);
        assertEquals(UserStatus.PENDING,user(id).getStatus());
        assertEquals(5,verifications.findByUserId(UUID.fromString(id)).block().snapshot().failedAttempts());
    }
    @Test void changedEmailRequiresNewVerificationAndRejectsOldCode() throws Exception {
        String id=create("old@example.com");
        http.post().uri("/api/users/{id}/email-verifications",id).exchange().expectStatus().isAccepted();
        String code=readCode();
        http.put().uri("/api/users/{id}",id).bodyValue(Map.of("email","new@example.com","displayName","New Name")).exchange().expectStatus().isOk();
        http.post().uri("/api/users/{id}/email-verifications/confirm",id).bodyValue(Map.of("code",code)).exchange().expectStatus().isBadRequest();
        assertEquals(UserStatus.PENDING,user(id).getStatus());
    }
    @Test void queriesValidationStatusAndCancellationFollowLifecycleRules() {
        String id=create("lifecycle@example.com");
        http.post().uri("/api/users").bodyValue(Map.of("email","LIFECYCLE@example.com","displayName","Duplicate")).exchange().expectStatus().isEqualTo(409);
        http.post().uri("/api/users").bodyValue(Map.of("email","invalid","displayName","Name")).exchange().expectStatus().isBadRequest();
        http.get().uri("/api/users/by-email?email=LIFECYCLE@example.com").exchange().expectStatus().isOk().expectBody().jsonPath("$.user.id").isEqualTo(id);
        http.get().uri("/api/users/email-availability?email=lifecycle@example.com").exchange().expectStatus().isOk().expectBody().jsonPath("$.available").isEqualTo(false);
        http.get().uri("/api/users?status=PENDING&page=0&size=1").exchange().expectStatus().isOk().expectBody().jsonPath("$.users.length()").isEqualTo(1);
        http.get().uri("/api/users?size=101").exchange().expectStatus().isBadRequest();
        http.get().uri("/api/users/{id}",UUID.randomUUID()).exchange().expectStatus().isNotFound();
        http.patch().uri("/api/users/{id}/status",id).bodyValue(Map.of("action","BLOCK")).exchange().expectStatus().isOk();
        http.post().uri("/api/users/{id}/email-verifications",id).exchange().expectStatus().isEqualTo(409);
        http.post().uri("/api/users/{id}/deletion",id).exchange().expectStatus().isAccepted();
        http.delete().uri("/api/users/{id}/deletion",id).exchange().expectStatus().isOk().expectBody().jsonPath("$.user.status").isEqualTo("BLOCKED");
        http.delete().uri("/api/users/{id}",id).exchange().expectStatus().isEqualTo(405);
    }
    @Test void webhookDeletesOnlyDueRecordsAndCascadesVerificationData() throws Exception {
        String id=create("due@example.com");
        http.post().uri("/api/users/{id}/email-verifications",id).exchange().expectStatus().isAccepted();
        http.post().uri("/api/users/{id}/deletion",id).exchange().expectStatus().isAccepted();
        http.post().uri("/internal/users/deletions/process").exchange().expectStatus().isOk().expectBody().jsonPath("$.deleted").isEqualTo(0);
        Instant now=Instant.now().minusSeconds(1);Instant requested=now.minus(User.DELETION_DELAY);
        jdbc.update("UPDATE users SET created_at=?, updated_at=?, deletion_requested_at=?, deletion_scheduled_at=? WHERE id=UUID_TO_BIN(?)",
                java.sql.Timestamp.from(requested.minusSeconds(1)),java.sql.Timestamp.from(requested),java.sql.Timestamp.from(requested),java.sql.Timestamp.from(now),id);
        http.post().uri("/internal/users/deletions/process").bodyValue(Map.of("batchSize",1)).exchange().expectStatus().isOk().expectBody().jsonPath("$.deleted").isEqualTo(1);
        assertNull(user(id));assertNull(verifications.findByUserId(UUID.fromString(id)).block());
        http.post().uri("/internal/users/deletions/process").exchange().expectStatus().isOk().expectBody().jsonPath("$.deleted").isEqualTo(0);
        http.post().uri("/internal/users/deletions/process").bodyValue(Map.of("batchSize",501)).exchange().expectStatus().isBadRequest();
    }
    @Test void cancellationMakesPreviouslySelectedCandidateIneligibleForPhysicalDeletion() {
        Instant due=Instant.now().minusSeconds(1);Instant requested=due.minus(User.DELETION_DELAY);
        User saved=users.save(User.restore(new UserState(UUID.randomUUID(),new Email("race@example.com"),"Race",UserStatus.DELETION_SCHEDULED,
                requested.minusSeconds(1),requested,null,requested,due,null,UserStatus.PENDING,null))).block();
        User stale=deletions.findDueForDeletion(10).blockFirst();
        saved.cancelDeletion();users.save(saved).block();
        assertFalse(deletions.deleteIfDue(stale).block()); assertNotNull(users.findById(saved.getId()).block());
    }
    private String create(String email) {
        var result=http.post().uri("/api/users").bodyValue(Map.of("email",email,"displayName","Test User")).exchange().expectStatus().isCreated()
                .expectBody().jsonPath("$.user.status").isEqualTo("PENDING").returnResult();
        var match=Pattern.compile("\"id\":\"([^\"]+)\"").matcher(new String(result.getResponseBody(),java.nio.charset.StandardCharsets.UTF_8));
        assertTrue(match.find()); return match.group(1);
    }
    private User user(String id) { return users.findById(UUID.fromString(id)).block(); }
    private String readCode() {
        String message=EMAIL_REQUESTS.poll();assertNotNull(message);
        var code=Pattern.compile("verification code is: ([0-9]{8})").matcher(message);assertTrue(code.find());
        assertTrue(message.contains("/users/verify?userId="));return code.group(1);
    }
}
