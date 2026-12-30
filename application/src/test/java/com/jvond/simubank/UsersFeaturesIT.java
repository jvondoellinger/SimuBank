package com.jvond.simubank;

import com.jvond.simubank.shared.payments.PaymentMethod;

import com.jvond.simubank.shared.payments.ActualPaymentMethod;

import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;

import com.jvond.simubank.apis.payments.adapters.stripe.StripePaymentProvider;

import com.jvond.simubank.apis.payments.adapters.stripe.StripePix;

import com.jvond.simubank.apis.users.domain.aggregates.*;
import com.jvond.simubank.apis.users.domain.ports.*;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.ports.PaymentRepository;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import com.jvond.simubank.apis.payments.adapters.stripe.StripeSandboxGateway;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy.ProviderResult;
import com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge;
import reactor.core.publisher.Mono;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository;
import org.springframework.security.web.server.csrf.ServerCsrfTokenRequestAttributeHandler;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
	webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
	properties = {"users.verification.secret=integration-test-secret-with-at-least-32-characters",
			"shared.password-hashing.pepper=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
			"authentication.qstash-webhook.allowed-cidrs=127.0.0.1/32,::1/128",
			"users.deletion.webhook.current-signing-key=integration-current-signing-key",
			"authentication.signing-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
			"authentication.encryption-key=AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE=",
			"authentication.access-lifetime=30s",
			"banking.schedules.webhook.current-signing-key=integration-current-signing-key",
			"banking.schedules.webhook.next-signing-key=integration-next-signing-key",
			"banking.schedules.webhook.url=https://simubank.example.invalid/internal/accounts/scheduled-payments/process",
			"authentication.stripe-webhook.current-signing-key=whsec_integration_test_secret",
			"authentication.stripe-webhook.allowed-ips=127.0.0.1,0:0:0:0:0:0:0:1", "authentication.renew-after=1s",
			"authentication.sessions.max-active=2", "authentication.http.allowed-origins=https://test.example",
			"authentication.http.max-requests=100",
			"authentication.http.administrator-ids=00000000-0000-4000-8000-000000000001",
			"users.deletion.webhook.next-signing-key=integration-next-signing-key",
			"users.deletion.webhook.url=https://simubank.example.invalid/internal/users/deletions/process"}
)
@org.springframework.context.annotation.Import(UsersFeaturesIT.UsersFeatureTestSecurity.class)
class UsersFeaturesIT {
	@org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
	static class UsersFeatureTestSecurity {
		@org.springframework.context.annotation.Bean
		@org.springframework.core.annotation.Order(-100)
		org.springframework.security.web.server.SecurityWebFilterChain usersFeatureTestChain(
			org.springframework.security.config.web.server.ServerHttpSecurity http
		) {
			var users = org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers.pathMatchers(
				"/api/users",
				"/api/users/**",
				"/users/verify"
			);
			org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher featureTest = exchange -> "true"
				.equals(exchange.getRequest().getHeaders().getFirst("X-Users-Feature-Test"))
					? org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher.MatchResult.match()
					: org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher.MatchResult
						.notMatch();

			return http.securityMatcher(
				new org.springframework.security.web.server.util.matcher.AndServerWebExchangeMatcher(users, featureTest)
			)
				.authorizeExchange(spec -> spec.anyExchange().permitAll())
				.csrf(
					spec -> spec.csrfTokenRepository(new CookieServerCsrfTokenRepository())
						.csrfTokenRequestHandler(new ServerCsrfTokenRequestAttributeHandler())
				)
				.httpBasic(org.springframework.security.config.web.server.ServerHttpSecurity.HttpBasicSpec::disable)
				.formLogin(org.springframework.security.config.web.server.ServerHttpSecurity.FormLoginSpec::disable)
				.build();
		}
	}

	private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");
	private static final org.testcontainers.containers.GenericContainer<?> REDIS = new org.testcontainers.containers.GenericContainer<>(
		"redis:7-alpine"
	).withExposedPorts(6379);
	private static final org.testcontainers.containers.GenericContainer<?> RABBIT = new org.testcontainers.containers.GenericContainer<>(
		"rabbitmq:4-alpine"
	).withEnv("RABBITMQ_DEFAULT_USER", "test").withEnv("RABBITMQ_DEFAULT_PASS", "testpass").withExposedPorts(5672);
	private static final GreenMail MAIL = new GreenMail(new ServerSetup(0, "127.0.0.1", ServerSetup.PROTOCOL_SMTP));
	private int nextMessage;

	@DynamicPropertySource
	static void configure(DynamicPropertyRegistry properties) {
		POSTGRES.start();
		REDIS.start();
		RABBIT.start();
		properties.add(
			"banking.jobs.uri",
			() -> "amqp://test:testpass@" + RABBIT.getHost() + ":" + RABBIT.getMappedPort(5672)
		);
		properties.add("spring.data.redis.url", () -> "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379));
		MAIL.setUser("smtp@example.invalid", "test-smtp-user", "test-smtp-password");
		MAIL.start();
		properties.add("spring.flyway.url", POSTGRES::getJdbcUrl);
		properties.add(
			"spring.r2dbc.url",
			() -> "r2dbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/" + POSTGRES
				.getDatabaseName()
		);
		properties.add("spring.r2dbc.username", POSTGRES::getUsername);
		properties.add("spring.r2dbc.password", POSTGRES::getPassword);
		properties.add("spring.flyway.user", POSTGRES::getUsername);
		properties.add("spring.flyway.password", POSTGRES::getPassword);
		properties.add("shared.email.sendpulse.host", () -> "127.0.0.1");
		properties.add("shared.email.sendpulse.port", () -> MAIL.getSmtp().getPort());
		properties.add("shared.email.sendpulse.username", () -> "test-smtp-user");
		properties.add("shared.email.sendpulse.password", () -> "test-smtp-password");
		properties.add("shared.email.sendpulse.sender", () -> "sender@example.invalid");
		properties.add("shared.email.sendpulse.security", () -> "NONE");
		properties.add("users.verification.public-base-url", () -> "http://localhost:8080");
	}

	@AfterAll
	static void stop() {
		MAIL.stop();
		POSTGRES.stop();
		REDIS.stop();
		RABBIT.stop();
	}

	@LocalServerPort
	int port;
	@org.springframework.test.context.bean.override.mockito.MockitoBean
	com.jvond.simubank.shared.identity.CurrentActor currentActor;
	@org.springframework.test.context.bean.override.mockito.MockitoBean
	com.jvond.simubank.apis.clients.domain.ports.AddressValidator clientAddresses;
	@org.springframework.test.context.bean.override.mockito.MockitoSpyBean
	StripeSandboxGateway stripeGateway;
	@org.springframework.test.context.bean.override.mockito.MockitoSpyBean
	StripePaymentProvider stripeProvider;
	@org.springframework.test.context.bean.override.mockito.MockitoSpyBean
	StripePix stripePix;
	@Autowired
	UserRepository users;
	@Autowired
	UserDeletionRepository deletions;
	@Autowired
	EmailVerificationRepository verifications;
	@Autowired
	DatabaseClient database;
	@Autowired
	org.springframework.data.redis.core.ReactiveStringRedisTemplate sessionRedis;
	@Autowired
	com.jvond.simubank.shared.accounts.AccountLedger ledger;
	@Autowired
	com.jvond.simubank.shared.passwords.PasswordHasher passwords;
	private WebTestClient http;

	@BeforeEach
	void setup() throws Exception {
		org.mockito.Mockito.when(currentActor.current())
			.thenReturn(
				reactor.core.publisher.Mono.just(
					new com.jvond.simubank.shared.identity.CurrentActor.Actor(UUID.randomUUID(), true)
				)
			);
		database.sql("DELETE FROM simubank.users").fetch().rowsUpdated().block();
		MAIL.purgeEmailFromAllMailboxes();
		nextMessage = 0;
		String csrf = UUID.randomUUID().toString();
		http = WebTestClient.bindToServer()
			.baseUrl("http://localhost:" + port)
			.defaultHeader("X-Users-Feature-Test", "true")
			.defaultCookie("XSRF-TOKEN", csrf)
			.defaultHeader("X-XSRF-TOKEN", csrf)
			.responseTimeout(Duration.ofSeconds(20))
			.build();
	}

	@Test
	void paymentRepositoryPreservesLeasesNullableFieldsAndIdempotency(
		@Autowired PaymentRepository payments,
		@Autowired ReactiveTransactionManager manager
	) {
		UUID owner = UUID.randomUUID();
		UUID id = UUID.randomUUID();
		String intent = "pi_" + id;
		Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
		Payment payment = new Payment(
			id,
			owner,
			Payment.Method.CARD,
			Payment.Direction.DEPOSIT,
			1000,
			"Repository test",
			Payment.Status.PENDING,
			null,
			null,
			null,
			null,
			null,
			0,
			0,
			now,
			now
		);

		// Keep the pending row invisible to the background worker until the test has settled it.
		var scenario = payments.insert(payment)
			.doOnNext(Assertions::assertTrue)
			.then(payments.insert(payment))
			.doOnNext(Assertions::assertFalse)
			.then(payments.get(id))
			.doOnNext(found -> assertEquals(payment, found))
			.then(payments.selectCardOutcome(owner, true))
			.doOnNext(Assertions::assertTrue)
			.then(payments.selectCardOutcome(owner, true))
			.doOnNext(Assertions::assertFalse)
			.then(payments.claim(Duration.ofMinutes(1)))
			.switchIfEmpty(reactor.core.publisher.Mono.error(new AssertionError("Missing lease")))
			.flatMap(claim -> {
				assertEquals(id, claim.payment().id());
				assertEquals(1, claim.attempts());
				return payments.retry(claim, Duration.ZERO);
			})
			.then(payments.lock(id))
			.flatMap(
				row -> payments.update(
					row,
					Payment.Status.SUCCEEDED,
					null,
					intent,
					null,
					null,
					0
				)
			)
			.doOnNext(row -> assertEquals(1, row.version()))
			.then(payments.registerEvent("evt_" + id, id))
			.doOnNext(Assertions::assertTrue)
			.then(payments.registerEvent("evt_" + id, id))
			.doOnNext(Assertions::assertFalse)
			.then(payments.lockByIntent(intent));
		Payment result = TransactionalOperator.create(manager).transactional(scenario).block(Duration.ofSeconds(20));
		assertNotNull(result);
		assertEquals(Payment.Status.SUCCEEDED, result.status());
		payments.deleteByUser(owner).block(Duration.ofSeconds(10));
		assertNull(payments.get(id).block(Duration.ofSeconds(10)));
	}

	@Test
	void peerPixCreditsOnlyTheOfflineBeneficiaryAndRejectsInvalidOrLateEvents() throws Exception {
		UUID sender = UUID.randomUUID(), receiver = UUID.randomUUID();
		UUID source = pixAccount(sender, "pix-sender@example.com");
		UUID destination = pixAccount(receiver, "pix-receiver@example.com");
		UUID other = pixAccount(UUID.randomUUID(), "pix-alternate@example.com");
		stubPix();
		String cookie = loginCookies("pix-sender@example.com").getFirst();
		UUID id = UUID.randomUUID();
		postPix(cookie, id, source).expectStatus().isBadRequest();
		postPix(cookie, id, UUID.randomUUID()).expectStatus().isBadRequest();
		postPix(cookie, id, destination).expectStatus().isAccepted();
		postPix(cookie, id, destination).expectStatus().isAccepted();
		postPix(cookie, id, other)
			.expectStatus()
			.isBadRequest()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("PAYMENT_IDEMPOTENCY_CONFLICT");
		awaitPix(id, cookie);
		pixSuccess(id, 999, "evt_wrong_" + id).expectStatus().isBadRequest();
		assertEquals(0L, balance(receiver));

		for (String event : List.of("evt_" + id, "evt_" + id, "evt_again_" + id)) {
			pixSuccess(id, 1000, event).expectStatus().isNoContent();
		}

		assertEquals(1000L, balance(receiver));
		assertEquals(0L, balance(sender));

		for (int i = 0; i < 60; i++) {
			long rows = database.sql("""
				SELECT count(*) AS total
				FROM simubank.statement_entries
				WHERE reference_id = :id
				    AND status = 'SUCCEEDED'
				    AND (
				        (user_id = :recipient AND direction = 'DEPOSIT')
				        OR (user_id = :sender AND direction = 'EXTERNAL_OUT')
				    )
				""")
				.bind("id", id)
				.bind("recipient", receiver)
				.bind("sender", sender)
				.map((row, metadata) -> row.get("total", Long.class))
				.one()
				.block();

			if (rows == 2) {
				return;
			}

			Thread.sleep(200);
		}

		fail("Missing Pix statement entries");
	}

	@Test
	void sharedPixSupportsCancellationExpiryAndConcurrentConfirmation() throws Exception {
		UUID receiver = UUID.randomUUID();
		pixAccount(receiver, "pix-owner@example.com");
		stubPix();
		String cookie = loginCookies("pix-owner@example.com").getFirst();
		UUID canceled = UUID.randomUUID(), expired = UUID.randomUUID(), race = UUID.randomUUID();
		UUID paid = UUID.randomUUID(), failed = UUID.randomUUID();
		List<UUID> charges = List.of(
			canceled,
			expired,
			race,
			paid,
			failed
		);

		for (UUID id : charges) {
			postPix(cookie, id, null).expectStatus().isAccepted();
		}

		for (UUID id : charges) {
			awaitPix(id, cookie);
		}

		pixAccount(UUID.randomUUID(), "pix-other@example.com");
		String outsider = loginCookies("pix-other@example.com").getFirst();
		http.get()
			.uri("/api/payments/" + paid)
			.cookie("__Host-simubank-access", outsider)
			.exchange()
			.expectStatus()
			.isNotFound();
		cancelPix(outsider, paid).expectStatus().isBadRequest();
		pixEvent(
			failed,
			1000,
			"evt_failure_" + failed,
			"payment_intent.payment_failed"
		).expectStatus().isNoContent();
		cancelPix(cookie, canceled).expectStatus().isAccepted();
		database.sql("""
			UPDATE simubank.payments
			SET pix_expires_at = now() - INTERVAL '1 minute'
			WHERE id = :id
			""")
			.bind("id", expired)
			.fetch()
			.rowsUpdated()
			.block();

		for (UUID id : List.of(canceled, expired, failed)) {
			pixSuccess(id, 1000, "evt_" + id).expectStatus().isNoContent();
		}

		assertEquals(0L, balance(receiver));
		pixSuccess(paid, 1000, "evt_" + paid).expectStatus().isNoContent();
		assertEquals(1000L, balance(receiver));
		var cancellation = java.util.concurrent.CompletableFuture.supplyAsync(
			() -> cancelPix(cookie, race).returnResult(Void.class).getStatus().value()
		);
		pixSuccess(race, 1000, "evt_" + race).expectStatus().isNoContent();
		int status = cancellation.get(20, java.util.concurrent.TimeUnit.SECONDS);
		assertTrue(status == 202 || status == 400);
		assertEquals(status == 202 ? 1000L : 2000L, balance(receiver));
	}

	@Test
	void pixByPhoneResolvesOnlyAnotherActiveAccount() throws Exception {
		UUID sender = UUID.randomUUID(), receiver = UUID.randomUUID();
		pixAccount(sender, "phone-sender@example.com");
		pixAccount(receiver, "phone-receiver@example.com");
		stubPix();
		String cookie = loginCookies("phone-sender@example.com")
			.getFirst();
		String receiverCookie = loginCookies("phone-receiver@example.com")
			.getFirst();
		String phone = accountField(receiverCookie, "phone");
		assertTrue(phone.matches("009[0-9]{8}"));
		for (String invalid : List.of(accountField(cookie, "phone"), "11912345678", "invalid")) {
			pixByKey(
				cookie,
				UUID.randomUUID(),
				"PHONE",
				invalid
			)
				.expectStatus()
				.isBadRequest();
		}

		UUID id = UUID.randomUUID();
		pixByKey(
			cookie,
			id,
			"PHONE",
			phone
		)
			.expectStatus()
			.isAccepted();
		awaitPix(id, cookie);
		pixSuccess(id, 1000, "evt_" + id)
			.expectStatus()
			.isNoContent();
		assertEquals(1000L, balance(receiver));
		assertEquals(0L, balance(sender));
	}

	@Test
	void randomPixKeyIsDistinctFromAccountIdAndRejectsOtherTypes() throws Exception {
		UUID sender = UUID.randomUUID(), receiver = UUID.randomUUID();
		pixAccount(sender, "key-sender@example.com");
		UUID account = pixAccount(receiver, "key-receiver@example.com");
		stubPix();
		String cookie = loginCookies("key-sender@example.com")
			.getFirst();
		String receiverCookie = loginCookies("key-receiver@example.com")
			.getFirst();
		String randomKey = accountField(receiverCookie, "randomKey");
		assertNotEquals(account.toString(), randomKey);

		var incompatibleTypes = List.of(
			"UNKNOWN",
			"CPF",
			"EMAIL",
			"PHONE"
		);

		for (String type : incompatibleTypes) {
			pixByKey(
				cookie,
				UUID.randomUUID(),
				type,
				randomKey
			)
				.expectStatus()
				.isBadRequest();
		}

		for (String invalid : List.of("abc", account.toString(), accountField(cookie, "randomKey"))) {
			pixByKey(
				cookie,
				UUID.randomUUID(),
				"RANDOM",
				invalid
			)
				.expectStatus()
				.isBadRequest();
		}

		UUID id = UUID.randomUUID();
		pixByKey(
			cookie,
			id,
			"RANDOM",
			randomKey
		)
			.expectStatus()
			.isAccepted();
		awaitPix(id, cookie);
		pixSuccess(id, 1000, "evt_" + id)
			.expectStatus()
			.isNoContent();
		assertEquals(1000L, balance(receiver));
		assertEquals(0L, balance(sender));
	}

	private String accountField(String cookie, String field) {
		var response = http.get()
			.uri("/api/accounts/me")
			.cookie("__Host-simubank-access", cookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.returnResult();

		return tools.jackson.databind.json.JsonMapper.builder()
			.build()
			.readTree(response.getResponseBody())
			.path(field)
			.asText();
	}

	private WebTestClient.ResponseSpec pixByKey(
		String cookie,
		UUID id,
		String type,
		String value
	) {
		return http.post()
			.uri("/api/payments/pix")
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"idempotencyKey",
					id,
					"amount",
					1000,
					"recipient",
					Map.of(
						"type",
						type,
						"value",
						value
					)
				)
			)
			.exchange();
	}

	private UUID pixAccount(UUID user, String email) throws Exception {
		createActiveUser(user, email);
		UUID account = UUID.randomUUID();
		database.sql("""
			INSERT INTO simubank.bank_accounts (id, user_id, client_id)
			VALUES (:id, :owner, :client)
			""")
			.bind("id", account)
			.bind("owner", user)
			.bind("client", UUID.randomUUID())
			.fetch()
			.rowsUpdated()
			.block();
		return account;
	}

	private void stubPix() {
		when(currentActor.current()).thenAnswer(
			invocation -> new com.jvond.simubank.apis.authentication.adapters.security.SecurityContextActor().current()
		);
		doReturn(true).when(stripeGateway).configured();
		doReturn(Mono.just(ActualPaymentMethod.of(PaymentMethod.PIX))).when(stripeProvider)
			.resolveActualMethod(startsWith("pi_peer_"));
		doReturn(Mono.empty()).when(stripeProvider).closeUnfinished(startsWith("pi_peer_"), isNull(), any());
		doAnswer(invocation -> {
			PaymentIntent p = invocation.getArgument(0);
			var pix = new PixCharge(
				null,
				"pix-test",
				"https://example.com/qr.png",
				Instant.now().plusSeconds(300)
			);

			return Mono.just(
				new ProviderResult(
					Payment.Status.REQUIRES_ACTION,
					"pi_peer_" + p.id(),
					null,
					null,
					null,
					pix
				)
			);
		}).when(stripePix).start(any());
	}

	private long balance(UUID user) {
		return database.sql("""
			SELECT balance
			FROM simubank.bank_accounts
			WHERE user_id = :id
			""")
			.bind("id", user)
			.map((row, metadata) -> row.get("balance", Long.class))
			.one()
			.block();
	}

	private WebTestClient.ResponseSpec postPix(String cookie, UUID id, UUID destination) {
		Map<String, Object> body = new HashMap<>(
			Map.of(
				"idempotencyKey",
				id,
				"amount",
				1000
			)
		);

		if (destination != null) {
			body.put("destinationAccount", destination);
		}

		return http.post()
			.uri("/api/payments/pix")
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.bodyValue(body)
			.exchange();
	}

	private WebTestClient.ResponseSpec cancelPix(String cookie, UUID id) {
		return http.delete()
			.uri("/api/payments/pix/" + id)
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.exchange();
	}

	private void awaitPix(UUID id, String cookie) throws Exception {
		for (int i = 0; i < 60; i++) {
			String status = database.sql("""
				SELECT status
				FROM simubank.payments
				WHERE id = :id
				""")
				.bind("id", id)
				.map((row, metadata) -> row.get("status", String.class))
				.one()
				.block();

			if (Payment.Status.REQUIRES_ACTION.name().equals(status)) {
				break;
			}

			Thread.sleep(200);
		}

		http.get()
			.uri("/api/payments/" + id)
			.cookie("__Host-simubank-access", cookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.copyPaste")
			.isEqualTo("pix-test")
			.jsonPath("$.qrCodeUrl")
			.isEqualTo("https://example.com/qr.png");
	}

	private WebTestClient.ResponseSpec pixSuccess(UUID id, long amount, String eventId) throws Exception {
		return pixEvent(
			id,
			amount,
			eventId,
			"payment_intent.succeeded"
		);
	}

	private WebTestClient.ResponseSpec pixEvent(
		UUID id,
		long amount,
		String eventId,
		String type
	) throws Exception {
		String raw = """
                {"id":"%s","type":"%s","livemode":false,"data":{"object":{
                "id":"pi_peer_%s","amount":%d,"currency":"brl","metadata":{"simubank_payment_id":"%s"}}}}
                """.formatted(
			eventId,
			type,
			id,
			amount,
			id
		);
		long timestamp = Instant.now().getEpochSecond();
		var mac = javax.crypto.Mac.getInstance("HmacSHA256");
		mac.init(
			new javax.crypto.spec.SecretKeySpec(
				"whsec_integration_test_secret".getBytes(StandardCharsets.UTF_8),
				"HmacSHA256"
			)
		);
		String signature = "t=" + timestamp + ",v1=" + HexFormat.of()
			.formatHex(mac.doFinal((timestamp + "." + raw).getBytes(StandardCharsets.UTF_8)));

		return http.post()
			.uri("/internal/payments/stripe/webhook")
			.contentType(org.springframework.http.MediaType.APPLICATION_JSON)
			.header("Stripe-Signature", signature)
			.bodyValue(raw)
			.exchange();
	}

	@Test
	void clientRegistrationAndVerifiedChangeUseDurableEvents() throws Exception {
		UUID owner = UUID.randomUUID();
		String email = "client-owner@example.com";
		createActiveUser(owner, email);
		org.mockito.Mockito.when(currentActor.current())
			.thenReturn(
				reactor.core.publisher.Mono.just(
					new com.jvond.simubank.shared.identity.CurrentActor.Actor(owner, false)
				)
			);
		org.mockito.Mockito.when(clientAddresses.validate(org.mockito.ArgumentMatchers.any()))
			.thenReturn(reactor.core.publisher.Mono.empty());
		String cookie = loginCookies(email).getFirst();
		Map<String, String> address = Map.of(
			"postalCode",
			"01001000",
			"street",
			"Praça da Sé",
			"number",
			"100",
			"neighborhood",
			"Sé",
			"city",
			"São Paulo",
			"state",
			"SP"
		);
		http.post()
			.uri("/api/clients")
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"cpf",
					"52998224725",
					"fullName",
					"Example Client",
					"birthDate",
					"1990-01-01",
					"address",
					address
				)
			)
			.exchange()
			.expectStatus()
			.isCreated()
			.expectBody()
			.jsonPath("$.cpf")
			.isEqualTo("***.***.***-25");
		var request = http.post()
			.uri("/api/clients/me/changes")
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.bodyValue(Map.of("fullName", "Changed Client"))
			.exchange()
			.expectStatus()
			.isAccepted()
			.expectBody()
			.returnResult();
		String requestId = tools.jackson.databind.json.JsonMapper.builder()
			.build()
			.readTree(request.getResponseBody())
			.get("requestId")
			.asText();
		assertTrue(MAIL.waitForIncomingEmail(10000, 1));
		var code = Pattern.compile("código de confirmação é ([0-9]{8})")
			.matcher(plainText(MAIL.getReceivedMessages()[0]));
		assertTrue(code.find());
		String route = "/api/clients/me/changes/" + requestId + "/confirm";
		String wrong = code.group(1).equals("00000000") ? "00000001" : "00000000";
		http.post()
			.uri(route)
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.bodyValue(Map.of("code", wrong))
			.exchange()
			.expectStatus()
			.isBadRequest();
		http.post()
			.uri(route)
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.bodyValue(Map.of("code", code.group(1)))
			.exchange()
			.expectStatus()
			.isNoContent();
		http.get()
			.uri("/api/clients/me")
			.cookie("__Host-simubank-access", cookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.fullName")
			.isEqualTo("Changed Client");
		assertEquals(
			0L,
			database.sql("""
				SELECT count(*) AS total
				FROM simubank.client_changes
				WHERE user_id = :id
				""")
				.bind("id", owner)
				.map((row, metadata) -> row.get("total", Long.class))
				.one()
				.block()
		);
	}

	@Test
	@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
		named = "STRIPE_SANDBOX_API_KEY",
		matches = "(?:sk|rk)_test_.+"
	)
	void sandboxCardPairAndRefundUpdateTheVirtualLedger() throws Exception {
		UUID owner = UUID.randomUUID();
		String email = "payments-sandbox@example.com";
		createActiveUser(owner, email);
		org.mockito.Mockito.when(currentActor.current())
			.thenReturn(
				reactor.core.publisher.Mono.just(
					new com.jvond.simubank.shared.identity.CurrentActor.Actor(owner, false)
				)
			);
		org.mockito.Mockito.when(clientAddresses.validate(org.mockito.ArgumentMatchers.any()))
			.thenReturn(reactor.core.publisher.Mono.empty());
		String cookie = loginCookies(email).getFirst();
		Map<String, String> address = Map.of(
			"postalCode",
			"01001000",
			"street",
			"Praça da Sé",
			"number",
			"101",
			"neighborhood",
			"Sé",
			"city",
			"São Paulo",
			"state",
			"SP"
		);
		http.post()
			.uri("/api/clients")
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"cpf",
					"11144477735",
					"fullName",
					"Sandbox Client",
					"birthDate",
					"1990-01-01",
					"address",
					address
				)
			)
			.exchange()
			.expectStatus()
			.isCreated();

		for (int i = 0; i < 30; i++) {
			long count = database.sql("""
				SELECT count(*) AS total
				FROM simubank.bank_accounts
				WHERE user_id = :id
				""")
				.bind("id", owner)
				.map((r, m) -> r.get("total", Long.class))
				.one()
				.block();

			if (count == 1) {
				break;
			}

			Thread.sleep(200);
		}

		http.get()
			.uri("/api/accounts/me")
			.cookie("__Host-simubank-access", cookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.balance")
			.isEqualTo(0);
		UUID first = UUID.randomUUID(), second = UUID.randomUUID();

		for (UUID id : List.of(first, second)) {
			http.post()
				.uri("/api/payments")
				.cookie("__Host-simubank-access", cookie)
				.header("Origin", "https://test.example")
				.bodyValue(
					Map.of(
						"idempotencyKey",
						id,
						"method",
						"DEBIT_CARD",
						"direction",
						"DEPOSIT",
						"amount",
						1000,
						"description",
						"Sandbox test"
					)
				)
				.exchange()
				.expectStatus()
				.isAccepted();
		}

		Map<UUID, String> settled = new HashMap<>();

		for (int i = 0; i < 80 && settled.size() < 2; i++) {
			for (UUID id : List.of(first, second)) {
				String status = database.sql("""
					SELECT status
					FROM simubank.payments
					WHERE id = :id
					""")
					.bind("id", id)
					.map((r, m) -> r.get("status", String.class))
					.one()
					.block();

				if ("SUCCEEDED".equals(status) || "FAILED".equals(status)) {
					settled.put(id, status);
				}
			}

			if (settled.size() < 2) {
				Thread.sleep(250);
			}
		}

		assertEquals(Set.of("SUCCEEDED", "FAILED"), new HashSet<>(settled.values()));
		UUID approved = settled.entrySet()
			.stream()
			.filter(e -> e.getValue().equals("SUCCEEDED"))
			.findFirst()
			.orElseThrow()
			.getKey();
		http.get()
			.uri("/api/payments/" + approved)
			.cookie("__Host-simubank-access", cookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.actualMethod")
			.isEqualTo("DEBIT_CARD");
		http.get()
			.uri("/api/accounts/me")
			.cookie("__Host-simubank-access", cookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.balance")
			.isEqualTo(1000);
		http.post()
			.uri("/api/payments/" + approved + "/refund")
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.exchange()
			.expectStatus()
			.isAccepted();
		String status = "";

		for (int i = 0; i < 60; i++) {
			status = database.sql("""
				SELECT status
				FROM simubank.payments
				WHERE id = :id
				""")
				.bind("id", approved)
				.map((r, m) -> r.get("status", String.class))
				.one()
				.block();

			if ("REFUNDED".equals(status)) {
				break;
			}

			Thread.sleep(250);
		}

		assertEquals("REFUNDED", status);
		long balance = database.sql("""
			SELECT balance
			FROM simubank.bank_accounts
			WHERE user_id = :id
			""")
			.bind("id", owner)
			.map((r, m) -> r.get("balance", Long.class))
			.one()
			.block();
		assertEquals(0, balance);

		for (int i = 0; i < 30; i++) {
			Long projected = database.sql(
				"""
					SELECT count(*) AS total
					FROM simubank.statement_status_history
					WHERE user_id = :user
					    AND reference_id = :id
					    AND status = 'REFUNDED'
					"""
			).bind("user", owner).bind("id", approved).map((r, m) -> r.get("total", Long.class)).one().block();

			if (projected == 1L) {
				break;
			}

			Thread.sleep(200);
		}

		String freshCookie = loginCookies(email).getFirst();
		http.get()
			.uri("/api/statements")
			.cookie("__Host-simubank-access", freshCookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.total")
			.isEqualTo(2);
		http.get()
			.uri("/api/statements/" + approved + "/history")
			.cookie("__Host-simubank-access", freshCookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$[0].status")
			.isEqualTo("PENDING")
			.jsonPath("$[3].status")
			.isEqualTo("REFUNDED");
	}

	private static final String SCHEDULES = "/api/accounts/me/scheduled-payments";
	private static final String TEST_ORIGIN = "https://test.example";
	private static final String SCHEDULE_DESCRIPTION = "Plano <mensal> & 'anual' \"2027\"";

	private record ScheduleOwner(
		WebTestClient client,
		UUID scheduleId
	) {
	}

	private ScheduleOwner newScheduleOwner(String email) {
		UUID owner = UUID.randomUUID();
		createActiveUser(owner, email);
		database.sql("""
			INSERT INTO simubank.bank_accounts (id, user_id, client_id)
			VALUES (:id, :owner, :client)
			""")
			.bind("id", UUID.randomUUID())
			.bind("owner", owner)
			.bind("client", UUID.randomUUID())
			.fetch()
			.rowsUpdated()
			.block();
		var client = WebTestClient.bindToServer()
			.baseUrl("http://localhost:" + port)
			.defaultCookie("__Host-simubank-access", loginCookies(email).getFirst())
			.defaultHeader("Origin", TEST_ORIGIN)
			.build();
		UUID id = UUID.randomUUID();
		client.post()
			.uri(SCHEDULES)
			.bodyValue(
				Map.of(
					"idempotencyKey",
					id,
					"method",
					"PIX",
					"amount",
					1000,
					"description",
					SCHEDULE_DESCRIPTION,
					"dueAt",
					Instant.now().plusSeconds(3600).toString()
				)
			)
			.exchange()
			.expectStatus()
			.isCreated();
		return new ScheduleOwner(client, id);
	}

	@Test
	void schedulesAreIsolatedBetweenAuthenticatedOwners() {
		var actor = new com.jvond.simubank.apis.authentication.adapters.security.SecurityContextActor();
		org.mockito.Mockito.when(currentActor.current()).thenAnswer(invocation -> actor.current());
		var first = newScheduleOwner("first-owner@example.com");
		var second = newScheduleOwner("second-owner@example.com");
		String otherSchedule = SCHEDULES + "/" + second.scheduleId();

		first.client()
			.get()
			.uri(SCHEDULES)
			.exchange()
			.expectStatus()
			.isOk()
			.expectHeader()
			.contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
			.expectHeader()
			.valueEquals("X-Content-Type-Options", "nosniff")
			.expectBody()
			.jsonPath("$.length()")
			.isEqualTo(1)
			.jsonPath("$[0].id")
			.isEqualTo(first.scheduleId().toString())
			.jsonPath("$[0].description")
			.isEqualTo(SCHEDULE_DESCRIPTION);

		first.client().get().uri(otherSchedule).exchange().expectStatus().isNotFound().expectBody().isEmpty();
		first.client()
			.get()
			.uri(SCHEDULES + "/" + UUID.randomUUID())
			.exchange()
			.expectStatus()
			.isNotFound()
			.expectBody()
			.isEmpty();
		first.client()
			.delete()
			.uri(otherSchedule)
			.exchange()
			.expectStatus()
			.isBadRequest()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("SCHEDULE_NOT_CANCELABLE");

		second.client()
			.get()
			.uri(otherSchedule)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.status")
			.isEqualTo("SCHEDULED");
		second.client().delete().uri(otherSchedule).exchange().expectStatus().isNoContent();
		second.client()
			.get()
			.uri(otherSchedule)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.status")
			.isEqualTo("CANCELED");
	}

	@Test
	void scheduledInternalTransferRunsOnceAndProjectsBothStatements() throws Exception {
		UUID sender = UUID.randomUUID(), receiver = UUID.randomUUID();
		String senderEmail = "schedule-sender@example.com", receiverEmail = "schedule-receiver@example.com";
		createActiveUser(sender, senderEmail);
		createActiveUser(receiver, receiverEmail);
		org.mockito.Mockito.when(currentActor.current())
			.thenAnswer(
				invocation -> new com.jvond.simubank.apis.authentication.adapters.security.SecurityContextActor()
					.current()
			);
		org.mockito.Mockito.when(clientAddresses.validate(org.mockito.ArgumentMatchers.any()))
			.thenReturn(reactor.core.publisher.Mono.empty());
		String senderCookie = loginCookies(senderEmail).getFirst(), receiverCookie = loginCookies(receiverEmail)
			.getFirst();
		Map<String, String> address = Map.of(
			"postalCode",
			"01001000",
			"street",
			"Praça da Sé",
			"number",
			"102",
			"neighborhood",
			"Sé",
			"city",
			"São Paulo",
			"state",
			"SP"
		);

		for (var item : List.of(Map.entry(senderCookie, "12345678909"), Map.entry(receiverCookie, "93541134780"))) {
			http.post()
				.uri("/api/clients")
				.cookie("__Host-simubank-access", item.getKey())
				.header("Origin", "https://test.example")
				.bodyValue(
					Map.of(
						"cpf",
						item.getValue(),
						"fullName",
						"Schedule Client",
						"birthDate",
						"1990-01-01",
						"address",
						address
					)
				)
				.exchange()
				.expectStatus()
				.isCreated();
		}

		for (int i = 0; i < 35; i++) {
			if (Boolean.TRUE.equals(ledger.hasAccount(sender).block()) && Boolean.TRUE.equals(
				ledger.hasAccount(receiver).block()
			)) {
				break;
			}

			Thread.sleep(200);
		}

		ledger.apply(
			sender,
			UUID.randomUUID(),
			com.jvond.simubank.shared.accounts.AccountLedger.Operation.DEPOSIT,
			com.jvond.simubank.shared.money.Money.brl(2000)
		).block();
		UUID destination = database.sql("""
			SELECT id
			FROM simubank.bank_accounts
			WHERE user_id = :user
			""")
			.bind("user", receiver)
			.map((r, m) -> r.get("id", UUID.class))
			.one()
			.block();
		UUID id = UUID.randomUUID();
		String route = "/api/accounts/me/scheduled-payments";
		Map<String, Object> body = Map.of(
			"idempotencyKey",
			id,
			"method",
			"INTERNAL_TRANSFER",
			"recipient",
			Map.of(
				"type",
				"CPF",
				"value",
				"935.411.347-80"
			),
			"amount",
			700,
			"description",
			"Scheduled transfer",
			"dueAt",
			Instant.now().plusSeconds(3).toString()
		);

		for (int i = 0; i < 2; i++)
			http.post()
				.uri(route)
				.cookie("__Host-simubank-access", senderCookie)
				.header("Origin", "https://test.example")
				.bodyValue(body)
				.exchange()
				.expectStatus()
				.isCreated();

		http.post().uri("/internal/accounts/scheduled-payments/process").exchange().expectStatus().isUnauthorized();
		Thread.sleep(3100);
		signedJobRequest("/internal/accounts/scheduled-payments/process", "").exchange().expectStatus().isOk();
		String status = "";

		for (int i = 0; i < 60; i++) {
			status = database.sql("""
				SELECT status
				FROM simubank.scheduled_payments
				WHERE id = :id
				""")
				.bind("id", id)
				.map((r, m) -> r.get("status", String.class))
				.one()
				.block();

			if ("COMPLETED".equals(status)) {
				break;
			}

			Thread.sleep(200);
		}

		assertEquals("COMPLETED", status);
		assertEquals(
			1300L,
			database.sql("""
				SELECT balance
				FROM simubank.bank_accounts
				WHERE user_id = :user
				""")
				.bind("user", sender)
				.map((r, m) -> r.get("balance", Long.class))
				.one()
				.block()
		);
		assertEquals(
			700L,
			database.sql("""
				SELECT balance
				FROM simubank.bank_accounts
				WHERE user_id = :user
				""")
				.bind("user", receiver)
				.map((r, m) -> r.get("balance", Long.class))
				.one()
				.block()
		);

		for (int i = 0; i < 30; i++) {
			Long count = database.sql("""
				SELECT count(*) AS total
				FROM simubank.statement_entries
				WHERE reference_id = :id
				""")
				.bind("id", id)
				.map((r, m) -> r.get("total", Long.class))
				.one()
				.block();

			if (count == 2L) {
				break;
			}

			Thread.sleep(200);
		}

		http.get()
			.uri("/api/statements")
			.cookie("__Host-simubank-access", senderCookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.items[0].direction")
			.isEqualTo("OUT");
		http.get()
			.uri("/api/statements")
			.cookie("__Host-simubank-access", receiverCookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.items[0].direction")
			.isEqualTo("IN");
		Map<String, String> emailKey = Map.of(
			"type",
			"EMAIL",
			"value",
			receiverEmail.toUpperCase(java.util.Locale.ROOT)
		);
		http.post()
			.uri("/api/accounts/me/transfers")
			.cookie("__Host-simubank-access", senderCookie)
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"recipient",
					emailKey,
					"reference",
					UUID.randomUUID(),
					"amount",
					50
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		assertEquals(750L, balance(receiver));
		assertEquals(1250L, balance(sender));

		UUID canceled = UUID.randomUUID();
		http.post()
			.uri(route)
			.cookie("__Host-simubank-access", senderCookie)
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"idempotencyKey",
					canceled,
					"method",
					"INTERNAL_TRANSFER",
					"destinationAccount",
					destination,
					"amount",
					100,
					"description",
					"Cancel test",
					"dueAt",
					Instant.now().plusSeconds(60).toString()
				)
			)
			.exchange()
			.expectStatus()
			.isCreated();
		http.delete()
			.uri(route + "/" + canceled)
			.cookie("__Host-simubank-access", senderCookie)
			.header("Origin", "https://test.example")
			.exchange()
			.expectStatus()
			.isNoContent();
		http.get()
			.uri(route + "/" + canceled)
			.cookie("__Host-simubank-access", senderCookie)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.status")
			.isEqualTo("CANCELED");
		String activeCookie = loginCookies(senderEmail).getFirst();
		http.post()
			.uri("/api/clients/me/changes")
			.cookie("__Host-simubank-access", activeCookie)
			.header("Origin", "https://test.example")
			.bodyValue(Map.of("fullName", "Pending erasure change"))
			.exchange()
			.expectStatus()
			.isAccepted();
		var secured = WebTestClient.bindToServer()
			.baseUrl("http://localhost:" + port)
			.responseTimeout(Duration.ofSeconds(20))
			.build();
		secured.post()
			.uri("/api/users/deletion")
			.cookie("__Host-simubank-access", activeCookie)
			.header("Origin", "https://test.example")
			.bodyValue(Map.of("userId", sender))
			.exchange()
			.expectStatus()
			.isAccepted();
		Instant due = Instant.now().minusSeconds(1), requested = due.minus(User.DELETION_DELAY);
		database.sql(
			"""
				UPDATE simubank.users
				SET created_at = :created,
				    updated_at = :requested,
				    deletion_requested_at = :requested,
				    deletion_scheduled_at = :due,
				    password_updated_at = :requested
				WHERE id = :id
				"""
		)
			.bind("created", requested.minusSeconds(1))
			.bind("requested", requested)
			.bind("due", due)
			.bind("id", sender)
			.fetch()
			.rowsUpdated()
			.block();
		signedDeletionRequest("{\"batchSize\":500}").exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.deleted")
			.isEqualTo(1);

		for (int i = 0; i < 50; i++) {
			Long count = database.sql(
				"""
					SELECT count(*) AS total
					FROM simubank.domain_event_outbox
					WHERE event_type = 'user.deleted.v1'
					    AND delivered_at IS NOT NULL
					    AND payload = '{}'::jsonb
					"""
			).map((r, m) -> r.get("total", Long.class)).one().block();

			if (count > 0) {
				break;
			}

			Thread.sleep(200);
		}

		for (String table : List.of(
			"clients",
			"bank_accounts",
			"statement_entries",
			"scheduled_payments",
			"payments",
			"client_changes"
		)) {
			Long count = database.sql("""
				SELECT count(*) AS total
				FROM simubank.%s
				WHERE user_id = :user
				""".formatted(table))
				.bind("user", sender)
				.map((r, m) -> r.get("total", Long.class))
				.one()
				.block();
			assertEquals(0L, count, table);
		}

		assertFalse(Boolean.TRUE.equals(sessionRedis.hasKey("simubank:auth:{" + sender + "}:sessions").block()));
		assertFalse(Boolean.TRUE.equals(sessionRedis.hasKey("simubank:auth:{" + sender + "}:blacklist").block()));
		assertEquals(
			1L,
			database.sql(
				"""
					SELECT count(*) AS total
					FROM simubank.statement_entries
					WHERE user_id = :user
					    AND reference_id = :id
					"""
			).bind("user", receiver).bind("id", id).map((r, m) -> r.get("total", Long.class)).one().block()
		);
		assertEquals(
			0L,
			database.sql(
				"""
					SELECT count(*) AS total
					FROM simubank.domain_event_outbox
					WHERE payload->>'userId' = :user
					    OR payload->>'sourceUserId' = :user
					    OR payload->>'destinationUserId' = :user
					"""
			).bind("user", sender.toString()).map((r, m) -> r.get("total", Long.class)).one().block()
		);
	}

	@Test
	@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
		named = "STRIPE_SANDBOX_API_KEY",
		matches = "(?:sk|rk)_test_.+"
	)
	void scheduledPixRequiresCheckoutAndVerifiedExpiryReleasesVirtualFunds() throws Exception {
		UUID owner = UUID.randomUUID();
		String email = "scheduled-pix@example.com";
		createActiveUser(owner, email);
		org.mockito.Mockito.when(currentActor.current())
			.thenReturn(
				reactor.core.publisher.Mono.just(
					new com.jvond.simubank.shared.identity.CurrentActor.Actor(owner, false)
				)
			);
		org.mockito.Mockito.when(clientAddresses.validate(org.mockito.ArgumentMatchers.any()))
			.thenReturn(reactor.core.publisher.Mono.empty());
		String cookie = loginCookies(email).getFirst();
		Map<String, String> address = Map.of(
			"postalCode",
			"01001000",
			"street",
			"Praça da Sé",
			"number",
			"103",
			"neighborhood",
			"Sé",
			"city",
			"São Paulo",
			"state",
			"SP"
		);
		http.post()
			.uri("/api/clients")
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"cpf",
					"39053344705",
					"fullName",
					"Scheduled Pix Client",
					"birthDate",
					"1990-01-01",
					"address",
					address
				)
			)
			.exchange()
			.expectStatus()
			.isCreated();

		for (int i = 0; i < 35; i++) {
			if (Boolean.TRUE.equals(ledger.hasAccount(owner).block())) {
				break;
			}

			Thread.sleep(200);
		}

		ledger.apply(
			owner,
			UUID.randomUUID(),
			com.jvond.simubank.shared.accounts.AccountLedger.Operation.DEPOSIT,
			com.jvond.simubank.shared.money.Money.brl(2000)
		).block();
		UUID id = UUID.randomUUID();
		String route = "/api/accounts/me/scheduled-payments";
		http.post()
			.uri(route)
			.cookie("__Host-simubank-access", cookie)
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"idempotencyKey",
					id,
					"method",
					"PIX",
					"amount",
					1000,
					"description",
					"Scheduled Pix sandbox",
					"dueAt",
					Instant.now().plusSeconds(2).toString()
				)
			)
			.exchange()
			.expectStatus()
			.isCreated();
		Thread.sleep(2100);
		signedJobRequest("/internal/accounts/scheduled-payments/process", "").exchange().expectStatus().isOk();
		String status = "";

		for (int i = 0; i < 80; i++) {
			status = database.sql("""
				SELECT status
				FROM simubank.scheduled_payments
				WHERE id = :id
				""")
				.bind("id", id)
				.map((r, m) -> r.get("status", String.class))
				.one()
				.block();

			if ("WAITING_ACTION".equals(status)) {
				break;
			}

			Thread.sleep(250);
		}

		assertEquals("WAITING_ACTION", status);
		assertEquals(
			1000L,
			database.sql("""
				SELECT reserved
				FROM simubank.bank_accounts
				WHERE user_id = :user
				""")
				.bind("user", owner)
				.map((r, m) -> r.get("reserved", Long.class))
				.one()
				.block()
		);
		String sessionId = database.sql("""
			SELECT session_id
			FROM simubank.payments
			WHERE id = :id
			""")
			.bind("id", id)
			.map((r, m) -> r.get("session_id", String.class))
			.one()
			.block();
		String key = System.getenv("STRIPE_SANDBOX_API_KEY");
		assertTrue(key.startsWith("sk_test_") || key.startsWith("rk_test_"));
		var request = java.net.http.HttpRequest.newBuilder(
			java.net.URI.create("https://api.stripe.com/v1/checkout/sessions/" + sessionId + "/expire")
		)
			.header("Authorization", "Bearer " + key)
			.header("Stripe-Version", "2026-12-16.endive")
			.POST(java.net.http.HttpRequest.BodyPublishers.noBody())
			.build();
		var expired = java.net.http.HttpClient.newHttpClient()
			.send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
		assertEquals(200, expired.statusCode());
		var mapper = tools.jackson.databind.json.JsonMapper.builder().build();
		var checkout = mapper.readTree(expired.body());
		assertFalse(checkout.path("livemode").asBoolean(true));
		assertEquals("expired", checkout.path("status").asText());
		var event = mapper.createObjectNode();
		event.put("id", "evt_" + UUID.randomUUID());
		event.put("type", "checkout.session.expired");
		event.put("livemode", false);
		event.putObject("data").set("object", checkout);
		String raw = mapper.writeValueAsString(event);
		long timestamp = Instant.now().getEpochSecond();
		var mac = javax.crypto.Mac.getInstance("HmacSHA256");
		mac.init(
			new javax.crypto.spec.SecretKeySpec(
				"whsec_integration_test_secret".getBytes(StandardCharsets.UTF_8),
				"HmacSHA256"
			)
		);
		String signature = "t=" + timestamp + ",v1=" + HexFormat.of()
			.formatHex(mac.doFinal((timestamp + "." + raw).getBytes(StandardCharsets.UTF_8)));
		http.post()
			.uri("/internal/payments/stripe/webhook")
			.contentType(org.springframework.http.MediaType.APPLICATION_JSON)
			.bodyValue(raw)
			.exchange()
			.expectStatus()
			.isForbidden();

		for (int i = 0; i < 2; i++)
			http.post()
				.uri("/internal/payments/stripe/webhook")
				.contentType(org.springframework.http.MediaType.APPLICATION_JSON)
				.header("Stripe-Signature", signature)
				.bodyValue(raw)
				.exchange()
				.expectStatus()
				.isNoContent();

		for (int i = 0; i < 30; i++) {
			status = database.sql("""
				SELECT status
				FROM simubank.scheduled_payments
				WHERE id = :id
				""")
				.bind("id", id)
				.map((r, m) -> r.get("status", String.class))
				.one()
				.block();

			if ("FAILED".equals(status)) {
				break;
			}

			Thread.sleep(200);
		}

		assertEquals("FAILED", status);
		assertEquals(
			0L,
			database.sql("""
				SELECT reserved
				FROM simubank.bank_accounts
				WHERE user_id = :user
				""")
				.bind("user", owner)
				.map((r, m) -> r.get("reserved", Long.class))
				.one()
				.block()
		);
	}

	@Test
	void productionSecurityAuthenticatesUsersRoutesAndEnforcesOwnership() {
		UUID ownerId = UUID.randomUUID();
		UUID otherId = UUID.randomUUID();
		String email = "owner-security@example.com";
		createActiveUser(ownerId, email);
		createActiveUser(otherId, "other-security@example.com");
		org.mockito.Mockito.when(currentActor.current())
			.thenAnswer(
				invocation -> new com.jvond.simubank.apis.authentication.adapters.security.SecurityContextActor()
					.current()
			);
		var cookies = loginCookies(email);
		var secured = WebTestClient.bindToServer()
			.baseUrl("http://localhost:" + port)
			.responseTimeout(Duration.ofSeconds(20))
			.build();
		secured.get().uri("/api/users/by-id?id=" + ownerId).exchange().expectStatus().isUnauthorized();
		secured.get()
			.uri("/api/users/by-id?id=" + ownerId)
			.cookie("__Host-simubank-access", cookies.getFirst())
			.exchange()
			.expectStatus()
			.isOk();
		secured.get()
			.uri("/api/users/by-id?id=" + otherId)
			.cookie("__Host-simubank-access", cookies.getFirst())
			.exchange()
			.expectStatus()
			.isForbidden()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("ACCESS_DENIED");
		secured.get()
			.uri("/api/users")
			.cookie("__Host-simubank-access", cookies.getFirst())
			.exchange()
			.expectStatus()
			.isForbidden();
		secured.post()
			.uri("/api/users/deletion")
			.header("Origin", "https://test.example")
			.cookie("__Host-simubank-access", cookies.getFirst())
			.bodyValue(Map.of("userId", otherId))
			.exchange()
			.expectStatus()
			.isForbidden();
		assertEquals(UserStatus.ACTIVE, users.findById(otherId).block().getStatus());
		secured.post()
			.uri("/api/users/password-recovery")
			.bodyValue(Map.of("email", email))
			.exchange()
			.expectStatus()
			.isAccepted();
	}

	@Test
	void authenticationPreservesSharedIdentityContractFailures() {
		String email = "shared-identity@example.com";
		String origin = "https://test.example";
		String password = "Test-only password 123!";
		Map<String, String> registration = Map.of(
			"email",
			email,
			"displayName",
			"Identity test",
			"password",
			password
		);
		http.post()
			.uri("/api/users/register")
			.header("Origin", origin)
			.bodyValue(registration)
			.exchange()
			.expectStatus()
			.isCreated()
			.expectBody()
			.jsonPath("$.verificationRequested")
			.isEqualTo(true);
		http.post()
			.uri("/api/users/register")
			.header("Origin", origin)
			.bodyValue(registration)
			.exchange()
			.expectStatus()
			.isEqualTo(409)
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("USER_CONFLICT");
		http.post()
			.uri("/api/users/register")
			.header("Origin", origin)
			.bodyValue(
				Map.of(
					"email",
					"invalid-policy@example.com",
					"displayName",
					"Identity test",
					"password",
					"short"
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("INVALID_REQUEST");

		for (String address : List.of(email, "missing-identity@example.com")) {
			http.post()
				.uri("/api/authentication/login")
				.header("Origin", origin)
				.bodyValue(
					Map.of(
						"email",
						address,
						"password",
						"Wrong password 456!"
					)
				)
				.exchange()
				.expectStatus()
				.isUnauthorized()
				.expectBody()
				.jsonPath("$.code")
				.isEqualTo("INVALID_CREDENTIALS");
		}

		assertEquals(UserStatus.PENDING, users.findByEmail(new Email(email)).block().getStatus());
	}

	@Test
	void administratorCanRevokeSpecificUsersSession() {
		UUID administratorId = UUID.fromString("00000000-0000-4000-8000-000000000001");
		String administratorEmail = "admin-authentication@example.com";
		String targetEmail = "target-authentication@example.com";
		UUID targetId = UUID.randomUUID();
		createActiveUser(administratorId, administratorEmail);
		createActiveUser(targetId, targetEmail);
		var administrator = loginCookies(administratorEmail);
		var target = loginCookies(targetEmail);
		http.get().uri("/actuator/health").exchange().expectStatus().isOk().expectHeader().exists("X-Request-Id");
		http.get().uri("/actuator/metrics").exchange().expectStatus().isUnauthorized();
		http.get()
			.uri("/actuator/metrics")
			.cookie("__Host-simubank-access", target.getFirst())
			.exchange()
			.expectStatus()
			.isForbidden();
		http.get()
			.uri(
				"/actuator/metrics/simubank.operation.duration?tag=component:authentication&tag=operation:LoginCommand"
			)
			.cookie("__Host-simubank-access", administrator.getFirst())
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.name")
			.isEqualTo("simubank.operation.duration");
		http.get()
			.uri("/actuator/metrics/http.server.requests")
			.cookie("__Host-simubank-access", administrator.getFirst())
			.exchange()
			.expectStatus()
			.isOk();
		String route = "/api/authentication/users/" + targetId + "/sessions";
		http.get()
			.uri(route)
			.cookie("__Host-simubank-access", target.getFirst())
			.exchange()
			.expectStatus()
			.isForbidden()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("ACCESS_DENIED");
		byte[] body = http.get()
			.uri(route)
			.cookie("__Host-simubank-access", administrator.getFirst())
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.length()")
			.isEqualTo(1)
			.returnResult()
			.getResponseBody();
		String sessionId = tools.jackson.databind.json.JsonMapper.builder()
			.build()
			.readTree(body)
			.get(0)
			.get("sessionId")
			.asText();
		http.delete()
			.uri(route + "/" + sessionId)
			.cookie("__Host-simubank-access", target.getFirst())
			.header("Origin", "https://test.example")
			.exchange()
			.expectStatus()
			.isForbidden();
		http.delete()
			.uri(route + "/" + sessionId)
			.cookie("__Host-simubank-access", administrator.getFirst())
			.header("Origin", "https://test.example")
			.exchange()
			.expectStatus()
			.isNoContent();
		http.get()
			.uri("/api/authentication/sessions")
			.cookie("__Host-simubank-access", target.getFirst())
			.exchange()
			.expectStatus()
			.isUnauthorized()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("TOKEN_REVOKED");
	}

	private void createActiveUser(UUID id, String email) {
		User user = User.register(id, new Email(email), "Authentication test");
		char[] raw = "Test-only password 123!".toCharArray();

		try {
			user.createPassword(
				new com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash(passwords.hash(raw).block())
			);
		} finally {
			Arrays.fill(raw, (char) 0);
		}

		user.activate();
		users.save(user).block();
	}

	@Test
	void rotatingAuthenticationCookiesAndOldestSessionEviction() throws Exception {
		String email = "authentication@example.com";
		http.post()
			.uri("/api/users/register")
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"email",
					email,
					"displayName",
					"Authentication Test",
					"password",
					"Test-only password 123!"
				)
			)
			.exchange()
			.expectStatus()
			.isCreated()
			.expectBody()
			.jsonPath("$.status")
			.isEqualTo("PENDING");
		String id = users.findByEmail(new Email(email)).block().getId().toString();
		http.post()
			.uri("/api/authentication/login")
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"email",
					email,
					"password",
					"Test-only password 123!"
				)
			)
			.exchange()
			.expectStatus()
			.isForbidden()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("EMAIL_NOT_VERIFIED");
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					readCode()
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		var initial = loginCookies(email);
		var second = loginCookies(email);
		var third = loginCookies(email);
		http.get()
			.uri("/api/authentication/sessions")
			.cookie("__Host-simubank-access", initial.getFirst())
			.exchange()
			.expectStatus()
			.isUnauthorized()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("TOKEN_REVOKED");
		http.get()
			.uri("/api/authentication/sessions")
			.cookie("__Host-simubank-access", third.getFirst())
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.length()")
			.isEqualTo(2);
		Thread.sleep(1100);
		var rotated = http.post()
			.uri("/api/authentication/refresh")
			.header("Origin", "https://test.example")
			.cookie("__Host-simubank-refresh", third.getLast())
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.access")
			.doesNotExist()
			.returnResult();
		String replacement = rotated.getResponseCookies().getFirst("__Host-simubank-access").getValue();
		http.post()
			.uri("/api/authentication/refresh")
			.header("Origin", "https://test.example")
			.cookie("__Host-simubank-refresh", third.getLast())
			.exchange()
			.expectStatus()
			.isUnauthorized()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("TOKEN_REVOKED");
		http.get()
			.uri("/api/authentication/sessions")
			.cookie("__Host-simubank-access", third.getFirst())
			.exchange()
			.expectStatus()
			.isUnauthorized()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("TOKEN_REVOKED");
		String[] parts = replacement.split("\\.", -1);
		parts[3] = (parts[3].startsWith("A") ? "B" : "A") + parts[3].substring(1);
		http.get()
			.uri("/api/authentication/sessions")
			.cookie("__Host-simubank-access", String.join(".", parts))
			.exchange()
			.expectStatus()
			.isUnauthorized()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("INVALID_TOKEN");
		http.post()
			.uri("/api/authentication/logout")
			.header("Origin", "https://test.example")
			.cookie("__Host-simubank-access", replacement)
			.exchange()
			.expectStatus()
			.isNoContent()
			.expectCookie()
			.maxAge("__Host-simubank-access", Duration.ZERO);
		http.get()
			.uri("/api/authentication/sessions")
			.cookie("__Host-simubank-access", replacement)
			.exchange()
			.expectStatus()
			.isUnauthorized()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("TOKEN_REVOKED");
		http.get()
			.uri("/api/authentication/sessions")
			.cookie("__Host-simubank-access", second.getFirst())
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.length()")
			.isEqualTo(1);
		http.post().uri("/api/users/deletion").bodyValue(Map.of("userId", id)).exchange().expectStatus().isAccepted();
		http.get()
			.uri("/api/authentication/sessions")
			.cookie("__Host-simubank-access", second.getFirst())
			.exchange()
			.expectStatus()
			.isUnauthorized()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("TOKEN_REVOKED");
		http.post()
			.uri("/api/authentication/login")
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"email",
					email,
					"password",
					"Test-only password 123!"
				)
			)
			.exchange()
			.expectStatus()
			.isForbidden()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("ACCOUNT_UNAVAILABLE");
		http.post()
			.uri("/api/users/deletion/cancellation")
			.bodyValue(Map.of("email", email))
			.exchange()
			.expectStatus()
			.isAccepted();
		String cancellation = cancellationCode();
		String wrong = cancellation.equals("00000000") ? "11111111" : "00000000";
		http.post()
			.uri("/api/users/deletion/cancellation/confirm")
			.bodyValue(
				Map.of(
					"email",
					email,
					"code",
					wrong
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();
		assertEquals(UserStatus.DELETION_SCHEDULED, user(id).getStatus());
		http.post()
			.uri("/api/users/deletion/cancellation/confirm")
			.bodyValue(
				Map.of(
					"email",
					email,
					"code",
					cancellation
				)
			)
			.exchange()
			.expectStatus()
			.isNoContent();
		assertEquals(UserStatus.ACTIVE, user(id).getStatus());
		var restored = loginCookies(email);
		http.get()
			.uri("/api/authentication/sessions")
			.cookie("__Host-simubank-access", restored.getFirst())
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.length()")
			.isEqualTo(1);
	}

	private List<String> loginCookies(String email) {
		var response = http.post()
			.uri("/api/authentication/login")
			.header("Origin", "https://test.example")
			.bodyValue(
				Map.of(
					"email",
					email,
					"password",
					"Test-only password 123!"
				)
			)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.access")
			.doesNotExist()
			.returnResult();
		var access = response.getResponseCookies().getFirst("__Host-simubank-access");
		var refresh = response.getResponseCookies().getFirst("__Host-simubank-refresh");
		assertNotNull(access);
		assertNotNull(refresh);
		assertTrue(access.isHttpOnly());
		assertTrue(access.isSecure());
		assertTrue(refresh.isHttpOnly());
		assertTrue(refresh.isSecure());
		assertEquals("Lax", access.getSameSite());
		assertEquals("/", access.getPath());
		return List.of(access.getValue(), refresh.getValue());
	}

	@Test
	void pendingUserReceivesEmailCodeAndOnlyConfirmationActivates() throws Exception {
		String id = create("pending@example.com");
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted()
			.expectBody()
			.jsonPath("$.expiresAt")
			.exists()
			.jsonPath("$.code")
			.doesNotExist();
		String code = readCode();
		assertEquals(8, code.length());
		http.get()
			.uri("/users/verify?id=" + id + "&code=" + code)
			.exchange()
			.expectStatus()
			.isOk()
			.expectHeader()
			.valueEquals("Referrer-Policy", "no-referrer");
		assertEquals(UserStatus.PENDING, user(id).getStatus());
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					code
				)
			)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.user.status")
			.isEqualTo("ACTIVE");
		assertNotNull(verifications.findByUserId(UUID.fromString(id)).block().snapshot().consumedAt());
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					code
				)
			)
			.exchange()
			.expectStatus()
			.isEqualTo(409);
	}

	@Test
	void emailVerificationUsesAddressAndCodeWithoutExposingUserId() throws Exception {
		String email = "verify-by-email@example.com";
		String id = create(email);
		String resend = "/api/users/email-verifications";
		String confirm = resend + "/confirm";
		http.post()
			.uri(resend)
			.bodyValue(Map.of("email", "missing@example.com"))
			.exchange()
			.expectStatus()
			.isAccepted()
			.expectBody()
			.isEmpty();
		http.post()
			.uri(resend)
			.bodyValue(Map.of("email", email))
			.exchange()
			.expectStatus()
			.isAccepted()
			.expectBody()
			.isEmpty();
		String code = readCode();
		http.post()
			.uri(resend)
			.bodyValue(Map.of("email", email))
			.exchange()
			.expectStatus()
			.isAccepted()
			.expectBody()
			.isEmpty();
		http.post()
			.uri(confirm)
			.bodyValue(
				Map.of(
					"email",
					"missing@example.com",
					"code",
					code
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("INVALID_CODE");
		http.post()
			.uri(confirm)
			.bodyValue(
				Map.of(
					"email",
					email,
					"userId",
					id,
					"code",
					code
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();
		assertEquals(UserStatus.PENDING, user(id).getStatus());
		http.post()
			.uri(confirm)
			.bodyValue(
				Map.of(
					"email",
					"Verify-By-Email@example.com",
					"code",
					code
				)
			)
			.exchange()
			.expectStatus()
			.isNoContent()
			.expectBody()
			.isEmpty();
		assertEquals(UserStatus.ACTIVE, user(id).getStatus());
		http.post()
			.uri(resend)
			.bodyValue(Map.of("email", email))
			.exchange()
			.expectStatus()
			.isAccepted()
			.expectBody()
			.isEmpty();
	}

	private WebTestClient.ResponseSpec expectVerificationHtml(WebTestClient.ResponseSpec response) {
		return response.expectStatus()
			.isOk()
			.expectHeader()
			.contentTypeCompatibleWith(MediaType.TEXT_HTML)
			.expectHeader()
			.valueEquals(
				"Content-Security-Policy",
				"default-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'"
			)
			.expectHeader()
			.valueEquals("X-Content-Type-Options", "nosniff")
			.expectHeader()
			.valueEquals("Referrer-Policy", "no-referrer")
			.expectHeader()
			.valueEquals("Cache-Control", "no-store");
	}

	@Test
	void rejectedVerificationCodeIsNotReflectedInResponse() {
		String marker = "<b>verification-marker</b>";
		WebTestClient.bindToServer()
			.baseUrl("http://localhost:" + port)
			.build()
			.get()
			.uri("/users/verify?id={id}&code={code}", UUID.randomUUID(), marker)
			.exchange()
			.expectStatus()
			.isBadRequest()
			.expectHeader()
			.contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
			.expectHeader()
			.valueEquals("X-Content-Type-Options", "nosniff")
			.expectBody(String.class)
			.value(body -> assertFalse(body.contains("verification-marker")));
	}

	@Test
	void emailFormConfirmsAndChangingActiveEmailRemovesAccess() throws Exception {
		String id = create("form@example.com");
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted();
		String code = readCode();
		var browser = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
		var form = expectVerificationHtml(browser.get().uri("/users/verify?id={id}&code={code}", id, code).exchange())
			.expectBody(String.class)
			.value(body -> assertTrue(body.contains("value=\"" + code + "\"")))
			.returnResult();
		String cookieName = "__Host-simubank-csrf";
		var cookie = form.getResponseCookies().getFirst(cookieName);
		assertNotNull(cookie);
		assertTrue(cookie.isHttpOnly());
		assertTrue(cookie.isSecure());
		var token = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(form.getResponseBody());
		assertTrue(token.find());
		String fields = "userId=" + id + "&code=" + code;
		String submission = fields + "&_csrf=" + java.net.URLEncoder.encode(token.group(1), StandardCharsets.UTF_8);

		browser.post()
			.uri("/users/verify")
			.contentType(MediaType.APPLICATION_FORM_URLENCODED)
			.bodyValue(submission)
			.exchange()
			.expectStatus()
			.isForbidden();

		for (String suffix : List.of("", "&_csrf=invalid")) {
			browser.post()
				.uri("/users/verify")
				.cookie(cookieName, cookie.getValue())
				.header("Origin", TEST_ORIGIN)
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.bodyValue(fields + suffix)
				.exchange()
				.expectStatus()
				.isForbidden();
		}
		assertEquals(UserStatus.PENDING, user(id).getStatus());
		expectVerificationHtml(
			browser.post()
				.uri("/users/verify")
				.cookie(cookieName, cookie.getValue())
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.bodyValue(submission)
				.exchange()
		);
		assertEquals(UserStatus.ACTIVE, user(id).getStatus());
		http.put()
			.uri("/api/users/email")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"email",
					"changed@example.com"
				)
			)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.user.status")
			.isEqualTo("PENDING");
		assertFalse(user(id).canAccess());
		assertEquals("Test User", user(id).getDisplayName());
	}

	@Test
	void expiredChallengeCannotActivateUser() throws Exception {
		String id = create("expired@example.com");
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted();
		String code = readCode();
		Instant expires = Instant.now().minusSeconds(1);
		database.sql(
			"""
				UPDATE simubank.user_email_verifications
				SET requested_at = :requested,
				    expires_at = :expires
				WHERE user_id = :id
				"""
		)
			.bind("requested", expires.minus(Duration.ofMinutes(15)))
			.bind("expires", expires)
			.bind("id", UUID.fromString(id))
			.fetch()
			.rowsUpdated()
			.block();
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					code
				)
			)
			.exchange()
			.expectStatus()
			.isEqualTo(410);
		assertEquals(UserStatus.PENDING, user(id).getStatus());
	}

	@Test
	void wrongCodesArePersistedAndCannotBypassAttemptLimit() throws Exception {
		String id = create("attempts@example.com");
		http.patch()
			.uri("/api/users/{id}/status", id)
			.bodyValue(Map.of("action", "ACTIVATE"))
			.exchange()
			.expectStatus()
			.isNotFound();
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted();
		String code = readCode();
		String wrong = code.equals("00000000") ? "11111111" : "00000000";

		for (int i = 0; i < 5; i++) {
			http.post()
				.uri("/api/users/email-verifications/confirm")
				.bodyValue(
					Map.of(
						"userId",
						id,
						"code",
						wrong
					)
				)
				.exchange()
				.expectStatus()
				.isBadRequest();
		}

		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					code
				)
			)
			.exchange()
			.expectStatus()
			.isEqualTo(429);
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isEqualTo(429);
		assertEquals(UserStatus.PENDING, user(id).getStatus());
		assertEquals(5, verifications.findByUserId(UUID.fromString(id)).block().snapshot().failedAttempts());
	}

	@Test
	void changedEmailRequiresNewVerificationAndRejectsOldCode() throws Exception {
		String id = create("old@example.com");
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted();
		String code = readCode();
		http.put()
			.uri("/api/users/email")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"email",
					"new@example.com"
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					code
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();
		assertEquals(UserStatus.PENDING, user(id).getStatus());
	}

	@Test
	void queriesValidationStatusAndCancellationFollowLifecycleRules() {
		String id = create("lifecycle@example.com");
		http.post()
			.uri("/api/users")
			.bodyValue(
				Map.of(
					"email",
					"LIFECYCLE@example.com",
					"displayName",
					"Duplicate",
					"password",
					"Test-only password 123!"
				)
			)
			.exchange()
			.expectStatus()
			.isEqualTo(409);
		http.post()
			.uri("/api/users")
			.bodyValue(
				Map.of(
					"email",
					"invalid",
					"displayName",
					"Name",
					"password",
					"Test-only password 123!"
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();
		http.get()
			.uri("/api/users/by-email?email=LIFECYCLE@example.com")
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.user.id")
			.isEqualTo(id);
		http.get()
			.uri("/api/users/email-availability?email=lifecycle@example.com")
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.available")
			.isEqualTo(false);
		http.get()
			.uri("/api/users?status=PENDING&page=0&size=1")
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.pagination.items.length()")
			.isEqualTo(1);
		http.get().uri("/api/users?size=101").exchange().expectStatus().isBadRequest();
		http.get().uri("/api/users/by-id?id={id}", UUID.randomUUID()).exchange().expectStatus().isNotFound();
		http.post().uri("/api/users/block").bodyValue(Map.of("userId", id)).exchange().expectStatus().isOk();
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isEqualTo(409);
		http.post().uri("/api/users/deletion").bodyValue(Map.of("userId", id)).exchange().expectStatus().isAccepted();
		http.post()
			.uri("/api/users/deletion/cancellation")
			.bodyValue(Map.of("email", "lifecycle@example.com"))
			.exchange()
			.expectStatus()
			.isAccepted();
		String cancellation = cancellationCode();
		http.post()
			.uri("/api/users/deletion/cancellation/confirm")
			.bodyValue(
				Map.of(
					"email",
					"lifecycle@example.com",
					"code",
					cancellation
				)
			)
			.exchange()
			.expectStatus()
			.isNoContent();
		assertEquals(UserStatus.BLOCKED, user(id).getStatus());
		http.delete().uri("/api/users?id={id}", id).exchange().expectStatus().isEqualTo(405);
	}

	@Test
	void blockingAndUnblockingRestorePendingStateWithoutActivating() {
		String id = create("block-pending@example.invalid");
		http.post().uri("/api/users/unblock").bodyValue(Map.of("userId", id)).exchange().expectStatus().isEqualTo(409);
		http.post()
			.uri("/api/users/block")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.user.status")
			.isEqualTo("BLOCKED");
		assertFalse(user(id).canAccess());
		http.post().uri("/api/users/block").bodyValue(Map.of("userId", id)).exchange().expectStatus().isEqualTo(409);
		http.post()
			.uri("/api/users/deactivate")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isEqualTo(409);
		http.post()
			.uri("/api/users/unblock")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.user.status")
			.isEqualTo("PENDING");
		assertEquals(UserStatus.PENDING, user(id).getStatus());
		assertFalse(user(id).canAccess());
	}

	@Test
	void dedicatedOperationsPreserveVerifiedStateAndDeactivateWithoutDeletion() throws Exception {
		String id = create("block-active@example.invalid");
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted();
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					readCode()
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		http.post().uri("/api/users/block").bodyValue(Map.of("userId", id)).exchange().expectStatus().isOk();
		http.post()
			.uri("/api/users/unblock")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.user.status")
			.isEqualTo("ACTIVE");
		assertTrue(user(id).canAccess());
		http.post()
			.uri("/api/users/deactivate")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.user.status")
			.isEqualTo("INACTIVE")
			.jsonPath("$.user.deactivatedAt")
			.exists();
		assertFalse(user(id).canAccess());
		assertTrue(user(id).getDeletionScheduledAt().isEmpty());
		http.post()
			.uri("/api/users/deactivate")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isEqualTo(409);
	}

	@Test
	void dedicatedOperationsReturnNotFoundAndRejectScheduledUsers() {
		for (String operation : List.of("block", "unblock", "deactivate")) {
			http.post()
				.uri("/api/users/" + operation)
				.bodyValue(Map.of("userId", UUID.randomUUID()))
				.exchange()
				.expectStatus()
				.isNotFound();
		}

		String id = create("scheduled-operations@example.invalid");
		http.post().uri("/api/users/deletion").bodyValue(Map.of("userId", id)).exchange().expectStatus().isAccepted();

		for (String operation : List.of("block", "unblock", "deactivate")) {
			http.post()
				.uri("/api/users/" + operation)
				.bodyValue(Map.of("userId", id))
				.exchange()
				.expectStatus()
				.isEqualTo(409);
		}

		assertEquals(UserStatus.DELETION_SCHEDULED, user(id).getStatus());
	}

	@Test
	void emailUpdatesDoNotChangeDisplayNameAndRejectDuplicatesAndInvalidEmails() {
		String id = create("email-only@example.invalid");
		String name = user(id).getDisplayName();
		create("already-used@example.invalid");
		http.put()
			.uri("/api/users/email")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"email",
					"ALREADY-USED@example.invalid"
				)
			)
			.exchange()
			.expectStatus()
			.isEqualTo(409);
		http.put()
			.uri("/api/users/email")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"email",
					"invalid"
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();
		assertEquals("email-only@example.invalid", user(id).getEmail().value());
		http.put()
			.uri("/api/users/email")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"email",
					"NEW-EMAIL@example.invalid"
				)
			)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.user.email")
			.isEqualTo("new-email@example.invalid");
		assertEquals(name, user(id).getDisplayName());
		http.put()
			.uri("/api/users/email")
			.bodyValue(
				Map.of(
					"userId",
					UUID.randomUUID(),
					"email",
					"missing@example.invalid"
				)
			)
			.exchange()
			.expectStatus()
			.isNotFound();
		http.post().uri("/api/users/block").bodyValue(Map.of("userId", id)).exchange().expectStatus().isOk();
		http.put()
			.uri("/api/users/email")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"email",
					"blocked-change@example.invalid"
				)
			)
			.exchange()
			.expectStatus()
			.isEqualTo(409);
	}

	@Test
	void userPagesCarryTheirMetadataAndNeverReturnAllUsers() {
		create("page-one@example.invalid");
		create("page-two@example.invalid");
		String blocked = create("page-blocked@example.invalid");
		http.post().uri("/api/users/block").bodyValue(Map.of("userId", blocked)).exchange().expectStatus().isOk();
		var ids = new java.util.ArrayList<String>();

		for (int page = 0; page < 2; page++) {
			http.get()
				.uri("/api/users?status=PENDING&page=" + page + "&size=1")
				.exchange()
				.expectStatus()
				.isOk()
				.expectBody()
				.jsonPath("$.pagination.page")
				.isEqualTo(page)
				.jsonPath("$.pagination.size")
				.isEqualTo(1)
				.jsonPath("$.pagination.items.length()")
				.isEqualTo(1)
				.jsonPath("$.pagination.items[0].status")
				.isEqualTo("PENDING")
				.jsonPath("$.pagination.items[0].id")
				.value(value -> ids.add((String) value));
		}

		assertEquals(2, new java.util.HashSet<>(ids).size());
		http.get()
			.uri("/api/users?status=PENDING&page=2&size=1")
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.pagination.page")
			.isEqualTo(2)
			.jsonPath("$.pagination.size")
			.isEqualTo(1)
			.jsonPath("$.pagination.items.length()")
			.isEqualTo(0);
		http.get().uri("/api/users?page=-1").exchange().expectStatus().isBadRequest();
		http.get().uri("/api/users?size=0").exchange().expectStatus().isBadRequest();
	}

	@Test
	void commandBodiesRequireAValidUserIdAndReadsUseTheUrl() {
		for (String route : List.of(
			"block",
			"unblock",
			"deactivate",
			"deletion",
			"email-verifications"
		)) {
			http.post().uri("/api/users/" + route).bodyValue(Map.of()).exchange().expectStatus().isBadRequest();
			http.post()
				.uri("/api/users/" + route)
				.bodyValue(Map.of("userId", "not-a-uuid"))
				.exchange()
				.expectStatus()
				.isBadRequest();
		}

		http.put()
			.uri("/api/users/email")
			.bodyValue(Map.of("email", "valid@example.invalid"))
			.exchange()
			.expectStatus()
			.isBadRequest();
		http.put()
			.uri("/api/users/password")
			.bodyValue(
				Map.of(
					"currentPassword",
					"Test-only password 123!",
					"newPassword",
					"Replacement password 456!"
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(Map.of("code", "12345678"))
			.exchange()
			.expectStatus()
			.isBadRequest();
		http.delete().uri("/api/users/deletion?id=" + UUID.randomUUID()).exchange().expectStatus().isEqualTo(405);
		http.post()
			.uri("/api/users/deletion/cancellation/confirm")
			.bodyValue(
				Map.of(
					"email",
					"missing@example.com",
					"code",
					"12345678"
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();
		http.get().uri("/api/users/by-id").exchange().expectStatus().isBadRequest();
		http.get().uri("/api/users/by-id?id=not-a-uuid").exchange().expectStatus().isBadRequest();
	}

	@Test
	void webhookDeletesOnlyDueRecordsAndCascadesVerificationData() throws Exception {
		String id = create("due@example.com");
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted();
		http.post().uri("/api/users/deletion").bodyValue(Map.of("userId", id)).exchange().expectStatus().isAccepted();
		signedDeletionRequest("").exchange().expectStatus().isOk().expectBody().jsonPath("$.deleted").isEqualTo(0);
		Instant now = Instant.now().minusSeconds(1);
		Instant requested = now.minus(User.DELETION_DELAY);
		database.sql(
			"""
				UPDATE simubank.users
				SET created_at = :created,
				    updated_at = :requested,
				    deletion_requested_at = :requested,
				    deletion_scheduled_at = :due,
				    password_updated_at = :requested
				WHERE id = :id
				"""
		)
			.bind("created", requested.minusSeconds(1))
			.bind("requested", requested)
			.bind("due", now)
			.bind("id", UUID.fromString(id))
			.fetch()
			.rowsUpdated()
			.block();
		signedDeletionRequest("{\"batchSize\":1}").exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.deleted")
			.isEqualTo(1);
		assertNull(user(id));
		assertNull(verifications.findByUserId(UUID.fromString(id)).block());
		signedDeletionRequest("").exchange().expectStatus().isOk().expectBody().jsonPath("$.deleted").isEqualTo(0);
		signedDeletionRequest("{\"batchSize\":501}").exchange().expectStatus().isBadRequest();
	}

	@Test
	void hourlyWebhookRejectsUnsignedAndDeletesOnlyExpiredRequests() throws Exception {
		String due = create("hourly-due@example.invalid");
		String pending = create("hourly-pending@example.invalid");

		for (String id : List.of(due, pending)) {
			http.post()
				.uri("/api/users/deletion")
				.bodyValue(Map.of("userId", id))
				.exchange()
				.expectStatus()
				.isAccepted();
		}

		Instant requestedAt = Instant.now().minus(Duration.ofDays(30)).minusSeconds(1);
		database.sql("""
			UPDATE simubank.users
			SET created_at = :created,
			    updated_at = :requested,
			    deletion_requested_at = :requested,
			    deletion_scheduled_at = :due,
			    password_updated_at = :requested
			WHERE id = :id
			""")
			.bind("created", requestedAt.minusSeconds(1))
			.bind("requested", requestedAt)
			.bind("due", requestedAt.plus(Duration.ofDays(30)))
			.bind("id", UUID.fromString(due))
			.fetch()
			.rowsUpdated()
			.block();
		http.post().uri("/internal/users/deletions/process").exchange().expectStatus().isUnauthorized();
		assertNotNull(user(due));
		signedDeletionRequest("{\"batchSize\":500}").exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.deleted")
			.isEqualTo(1);
		assertNull(user(due));
		assertNotNull(user(pending));
		signedDeletionRequest("{\"batchSize\":500}").exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.deleted")
			.isEqualTo(0);
	}

	private WebTestClient.RequestHeadersSpec<?> signedDeletionRequest(String body) throws Exception {
		return signedJobRequest("/internal/users/deletions/process", body);
	}

	private WebTestClient.RequestHeadersSpec<?> signedJobRequest(String path, String body) throws Exception {
		var encoder = Base64.getUrlEncoder().withoutPadding();
		var json = tools.jackson.databind.json.JsonMapper.builder().build();
		long now = Instant.now().getEpochSecond();
		String header = encoder.encodeToString(json.writeValueAsBytes(Map.of("alg", "HS256")));
		byte[] rawBody = body.getBytes(StandardCharsets.UTF_8);
		String claims = encoder.encodeToString(
			json.writeValueAsBytes(
				Map.of(
					"iss",
					"Upstash",
					"sub",
					"https://simubank.example.invalid" + path,
					"exp",
					now + 60,
					"nbf",
					now - 60,
					"body",
					encoder.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(rawBody))
				)
			)
		);
		String message = header + "." + claims;
		javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
		mac.init(
			new javax.crypto.spec.SecretKeySpec(
				"integration-current-signing-key".getBytes(StandardCharsets.UTF_8),
				"HmacSHA256"
			)
		);
		String signature = message + "." + encoder.encodeToString(
			mac.doFinal(message.getBytes(StandardCharsets.US_ASCII))
		);
		var request = http.post().uri(path).header("Upstash-Signature", signature);

		return body.isEmpty()
			? request
			: request.contentType(org.springframework.http.MediaType.APPLICATION_JSON).bodyValue(rawBody);
	}

	@Test
	void cancellationMakesPreviouslySelectedCandidateIneligibleForPhysicalDeletion() {
		Instant due = Instant.now().minusSeconds(1);
		Instant requested = due.minus(User.DELETION_DELAY);
		User saved = users.save(
			User.restore(
				new UserState(
					UUID.randomUUID(),
					new Email("race@example.com"),
					"Race",
					UserStatus.DELETION_SCHEDULED,
					requested.minusSeconds(1),
					requested,
					null,
					requested,
					due,
					null,
					UserStatus.PENDING,
					null,
					null,
					null
				)
			)
		).block();
		User stale = deletions.findDueForDeletion(10).blockFirst();
		saved.cancelDeletion();
		users.save(saved).block();
		assertFalse(deletions.deleteIfDue(stale).block());
		assertNotNull(users.findById(saved.getId()).block());
	}

	@Test
	void registrationPersistsOnlyEncodedCredentialsAndResponsesNeverExposeThem() {
		String id = create("credentials@example.invalid");
		var saved = user(id);
		String encoded = saved.getPasswordHash().orElseThrow().value();
		assertTrue(encoded.contains("$argon2id$"));
		assertNotEquals("Test-only password 123!", encoded);
		assertTrue(passwords.matches("Test-only password 123!".toCharArray(), encoded).block());
		assertEquals(
			encoded,
			database.sql("""
				SELECT password_hash
				FROM simubank.users
				WHERE id = :id
				""")
				.bind("id", UUID.fromString(id))
				.map((row, meta) -> row.get("password_hash", String.class))
				.one()
				.block()
		);
		http.get()
			.uri("/api/users/by-id?id={id}", id)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.user.password")
			.doesNotExist()
			.jsonPath("$.user.passwordHash")
			.doesNotExist();
		http.get()
			.uri("/api/users")
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.pagination.items[0].passwordHash")
			.doesNotExist();
	}

	@Test
	void passwordChangesRequireCurrentPasswordAndPreservePendingAndActiveStates() throws Exception {
		String id = create("change-password@example.invalid");
		String original = user(id).getPasswordHash().orElseThrow().value();
		http.put()
			.uri("/api/users/password")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"currentPassword",
					"Incorrect password 111!",
					"newPassword",
					"Replacement password 456!"
				)
			)
			.exchange()
			.expectStatus()
			.isForbidden()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("INVALID_CURRENT_PASSWORD");
		assertEquals(original, user(id).getPasswordHash().orElseThrow().value());
		http.put()
			.uri("/api/users/password")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"currentPassword",
					"Test-only password 123!",
					"newPassword",
					"Replacement password 456!"
				)
			)
			.exchange()
			.expectStatus()
			.isOk()
			.expectHeader()
			.valueEquals("Cache-Control", "no-store")
			.expectBody()
			.jsonPath("$.userId")
			.isEqualTo(id)
			.jsonPath("$.passwordUpdatedAt")
			.exists()
			.jsonPath("$.passwordHash")
			.doesNotExist()
			.jsonPath("$.password")
			.doesNotExist();
		String replacement = user(id).getPasswordHash().orElseThrow().value();
		assertNotEquals(original, replacement);
		assertEquals(UserStatus.PENDING, user(id).getStatus());
		assertFalse(passwords.matches("Test-only password 123!".toCharArray(), replacement).block());
		assertTrue(passwords.matches("Replacement password 456!".toCharArray(), replacement).block());
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted();
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					readCode()
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		assertEquals(replacement, user(id).getPasswordHash().orElseThrow().value());
		http.put()
			.uri("/api/users/password")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"currentPassword",
					"Replacement password 456!",
					"newPassword",
					"Second replacement 789!"
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		assertEquals(UserStatus.ACTIVE, user(id).getStatus());
	}

	@Test
	void credentialValidationAndLegacyUsersCannotBypassPasswordProof() {
		http.post()
			.uri("/api/users")
			.bodyValue(
				Map.of(
					"email",
					"missing-password@example.invalid",
					"displayName",
					"User"
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();

		for (String value : new String[]{"short", " ".repeat(15), "x".repeat(129)}) {
			http.post()
				.uri("/api/users")
				.bodyValue(
					Map.of(
						"email",
						"invalid-password@example.invalid",
						"displayName",
						"User",
						"password",
						value
					)
				)
				.exchange()
				.expectStatus()
				.isBadRequest();
		}

		String id = create("validation@example.invalid");
		http.put()
			.uri("/api/users/password")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"newPassword",
					"Replacement password 456!"
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();
		http.put()
			.uri("/api/users/password")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"currentPassword",
					"Test-only password 123!",
					"newPassword",
					"Test-only password 123!"
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();
		http.put()
			.uri("/api/users/password")
			.bodyValue(
				Map.of(
					"userId",
					UUID.randomUUID(),
					"currentPassword",
					"Test-only password 123!",
					"newPassword",
					"Replacement password 456!"
				)
			)
			.exchange()
			.expectStatus()
			.isNotFound();
		User legacy = users.save(User.register(UUID.randomUUID(), new Email("legacy@example.invalid"), "Legacy"))
			.block();
		http.put()
			.uri("/api/users/password")
			.bodyValue(
				Map.of(
					"userId",
					legacy.getId(),
					"currentPassword",
					"Test-only password 123!",
					"newPassword",
					"Replacement password 456!"
				)
			)
			.exchange()
			.expectStatus()
			.isEqualTo(409);
		assertTrue(users.findById(legacy.getId()).block().getPasswordHash().isEmpty());
	}

	@Test
	void restrictedUsersCannotChangeCredentialsAndProfileUpdatesPreserveTheHash() {
		String profile = create("profile-password@example.invalid");
		String hash = user(profile).getPasswordHash().orElseThrow().value();
		var changedAt = user(profile).getPasswordUpdatedAt();
		http.put()
			.uri("/api/users/email")
			.bodyValue(
				Map.of(
					"userId",
					profile,
					"email",
					"new-profile@example.invalid"
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		assertEquals(hash, user(profile).getPasswordHash().orElseThrow().value());
		assertEquals(changedAt, user(profile).getPasswordUpdatedAt());

		for (String action : new String[]{"BLOCK", "DEACTIVATE", "SCHEDULE"}) {
			String id = create(action.toLowerCase() + "-password@example.invalid");
			String original = user(id).getPasswordHash().orElseThrow().value();

			if (action.equals("SCHEDULE")) {
				http.post()
					.uri("/api/users/deletion")
					.bodyValue(Map.of("userId", id))
					.exchange()
					.expectStatus()
					.isAccepted();
			} else {
				http.post()
					.uri("/api/users/" + action.toLowerCase(java.util.Locale.ROOT))
					.bodyValue(Map.of("userId", id))
					.exchange()
					.expectStatus()
					.isOk();
			}

			http.put()
				.uri("/api/users/password")
				.bodyValue(
					Map.of(
						"userId",
						id,
						"currentPassword",
						"Test-only password 123!",
						"newPassword",
						"Replacement password 456!"
					)
				)
				.exchange()
				.expectStatus()
				.isEqualTo(409);
			assertEquals(original, user(id).getPasswordHash().orElseThrow().value());
		}
	}

	@Test
	void passwordRecoveryUsesDedicatedCodeAndNotifiesAfterReset() throws Exception {
		String email = "recovery@example.invalid";
		String id = create(email);
		String oldHash = user(id).getPasswordHash().orElseThrow().value();
		http.post()
			.uri("/api/users/password-recovery")
			.bodyValue(Map.of("email", email))
			.exchange()
			.expectStatus()
			.isAccepted()
			.expectBody()
			.isEmpty();
		assertEquals(0, MAIL.getReceivedMessages().length);
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted();
		String activationCode = readCode();
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					activationCode
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		http.post()
			.uri("/api/users/password-recovery")
			.bodyValue(Map.of("email", "missing@example.invalid"))
			.exchange()
			.expectStatus()
			.isAccepted()
			.expectBody()
			.isEmpty();
		http.post()
			.uri("/api/users/password-recovery")
			.bodyValue(Map.of("email", email.toUpperCase(Locale.ROOT)))
			.exchange()
			.expectStatus()
			.isAccepted()
			.expectBody()
			.isEmpty();
		String code = readRecoveryCode();
		String digest = database.sql("""
			SELECT digest
			FROM simubank.user_password_recoveries
			WHERE user_id = :id
			""")
			.bind("id", UUID.fromString(id))
			.map((row, metadata) -> row.get("digest", String.class))
			.one()
			.block();
		assertNotNull(digest);
		assertTrue(digest.matches("[a-f0-9]{64}"));
		assertNotEquals(code, digest);
		String incorrect = code.equals("00000000") ? "00000001" : "00000000";
		http.post()
			.uri("/api/users/password-recovery/confirm")
			.bodyValue(
				Map.of(
					"email",
					email,
					"code",
					incorrect,
					"newPassword",
					"Recovered password 456!"
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest()
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("INVALID_CODE");
		assertEquals(oldHash, user(id).getPasswordHash().orElseThrow().value());
		http.post()
			.uri("/api/users/password-recovery/confirm")
			.bodyValue(
				Map.of(
					"email",
					email,
					"code",
					code,
					"newPassword",
					"Recovered password 456!"
				)
			)
			.exchange()
			.expectStatus()
			.isNoContent();
		User recovered = user(id);
		assertEquals(UserStatus.ACTIVE, recovered.getStatus());
		assertNotEquals(oldHash, recovered.getPasswordHash().orElseThrow().value());
		assertTrue(
			passwords.matches(
				"Recovered password 456!".toCharArray(),
				recovered.getPasswordHash().orElseThrow().value()
			).block()
		);
		assertFalse(
			passwords.matches(
				"Test-only password 123!".toCharArray(),
				recovered.getPasswordHash().orElseThrow().value()
			).block()
		);
		assertTrue(MAIL.waitForIncomingEmail(2000, nextMessage + 1));
		assertTrue(
			plainText(MAIL.getReceivedMessages()[nextMessage++]).contains("Your SimuBank password has been reset")
		);
		http.post()
			.uri("/api/users/password-recovery/confirm")
			.bodyValue(
				Map.of(
					"email",
					email,
					"code",
					code,
					"newPassword",
					"Different new password 789!"
				)
			)
			.exchange()
			.expectStatus()
			.isBadRequest();
	}

	@Test
	void exhaustedRecoveryAttemptsDoNotBlockTheAccountOrResetOnResend() throws Exception {
		String email = "limited-recovery@example.invalid";
		String id = create(email);
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted();
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					readCode()
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		http.post()
			.uri("/api/users/password-recovery")
			.bodyValue(Map.of("email", email))
			.exchange()
			.expectStatus()
			.isAccepted();
		String code = readRecoveryCode();
		String wrong = code.equals("00000000") ? "00000001" : "00000000";

		for (int i = 0; i < 5; i++) {
			http.post()
				.uri("/api/users/password-recovery/confirm")
				.bodyValue(
					Map.of(
						"email",
						email,
						"code",
						wrong,
						"newPassword",
						"Recovered password 456!"
					)
				)
				.exchange()
				.expectStatus()
				.isBadRequest();
		}

		http.post()
			.uri("/api/users/password-recovery/confirm")
			.bodyValue(
				Map.of(
					"email",
					email,
					"code",
					code,
					"newPassword",
					"Recovered password 456!"
				)
			)
			.exchange()
			.expectStatus()
			.isEqualTo(429)
			.expectBody()
			.jsonPath("$.code")
			.isEqualTo("TOO_MANY_ATTEMPTS");
		http.post()
			.uri("/api/users/password-recovery")
			.bodyValue(Map.of("email", email))
			.exchange()
			.expectStatus()
			.isAccepted();
		assertEquals(2, MAIL.getReceivedMessages().length);
		assertEquals(UserStatus.ACTIVE, user(id).getStatus());
		assertEquals(
			5,
			database.sql("""
				SELECT failed_attempts
				FROM simubank.user_password_recoveries
				WHERE user_id = :id
				""")
				.bind("id", UUID.fromString(id))
				.map((row, metadata) -> row.get("failed_attempts", Integer.class))
				.one()
				.block()
		);
		http.put()
			.uri("/api/users/password")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"currentPassword",
					"Test-only password 123!",
					"newPassword",
					"Replacement password 456!"
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		assertEquals(UserStatus.ACTIVE, user(id).getStatus());
	}

	@Test
	void concurrentRecoveryAttemptsCannotBypassSharedAccountLimit() throws Exception {
		String email = "concurrent-recovery@example.invalid";
		String id = create(email);
		http.post()
			.uri("/api/users/email-verifications")
			.bodyValue(Map.of("userId", id))
			.exchange()
			.expectStatus()
			.isAccepted();
		http.post()
			.uri("/api/users/email-verifications/confirm")
			.bodyValue(
				Map.of(
					"userId",
					id,
					"code",
					readCode()
				)
			)
			.exchange()
			.expectStatus()
			.isOk();
		http.post()
			.uri("/api/users/password-recovery")
			.bodyValue(Map.of("email", email))
			.exchange()
			.expectStatus()
			.isAccepted();
		String code = readRecoveryCode();
		String wrong = code.equals("00000000") ? "00000001" : "00000000";

		try (var executor = java.util.concurrent.Executors.newFixedThreadPool(8)) {
			var futures = new ArrayList<java.util.concurrent.Future<Integer>>();

			for (int i = 0; i < 8; i++) {
				futures.add(
					executor.submit(
						() -> http.post()
							.uri("/api/users/password-recovery/confirm")
							.bodyValue(
								Map.of(
									"email",
									email,
									"code",
									wrong,
									"newPassword",
									"Recovered password 456!"
								)
							)
							.exchange()
							.expectBody()
							.returnResult()
							.getStatus()
							.value()
					)
				);
			}

			var statuses = new ArrayList<Integer>();

			for (var future : futures)
				statuses.add(future.get());

			assertEquals(5L, statuses.stream().filter(status -> status == 400).count());
			assertEquals(3L, statuses.stream().filter(status -> status == 429).count());
		}

		assertEquals(
			5,
			database.sql("""
				SELECT failed_attempts
				FROM simubank.user_password_recoveries
				WHERE user_id = :id
				""")
				.bind("id", UUID.fromString(id))
				.map((row, metadata) -> row.get("failed_attempts", Integer.class))
				.one()
				.block()
		);
		assertEquals(UserStatus.ACTIVE, user(id).getStatus());
	}

	private String readRecoveryCode() throws Exception {
		assertTrue(MAIL.waitForIncomingEmail(2000, nextMessage + 1));
		var code = Pattern.compile("password recovery code is: ([0-9]{8})")
			.matcher(plainText(MAIL.getReceivedMessages()[nextMessage++]));
		assertTrue(code.find());
		return code.group(1);
	}

	private String create(String email) {
		var result = http.post()
			.uri("/api/users")
			.bodyValue(
				Map.of(
					"email",
					email,
					"displayName",
					"Test User",
					"password",
					"Test-only password 123!"
				)
			)
			.exchange()
			.expectStatus()
			.isCreated()
			.expectBody()
			.jsonPath("$.user.status")
			.isEqualTo("PENDING")
			.jsonPath("$.user.passwordHash")
			.doesNotExist()
			.jsonPath("$.user.password")
			.doesNotExist()
			.returnResult();
		var match = Pattern.compile("\"id\":\"([^\"]+)\"")
			.matcher(new String(result.getResponseBody(), java.nio.charset.StandardCharsets.UTF_8));
		assertTrue(match.find());
		return match.group(1);
	}

	private User user(String id) {
		return users.findById(UUID.fromString(id)).block();
	}

	private String cancellationCode() {
		assertTrue(MAIL.waitForIncomingEmail(2000, nextMessage + 1));

		try {
			String message = plainText(MAIL.getReceivedMessages()[nextMessage++]);
			var match = Pattern.compile("deletion cancellation code is: ([0-9]{8})").matcher(message);
			assertTrue(match.find());
			return match.group(1);
		} catch (Exception error) {
			throw new AssertionError("Could not read cancellation email.", error);
		}
	}

	private String readCode() {
		assertTrue(MAIL.waitForIncomingEmail(2000, nextMessage + 1));

		try {
			String message = plainText(MAIL.getReceivedMessages()[nextMessage++]);
			var code = Pattern.compile("verification code is: ([0-9]{8})").matcher(message);
			assertTrue(code.find());
			assertTrue(message.contains("/users/verify?id="));
			return code.group(1);
		} catch (Exception error) {
			throw new AssertionError("Could not read the test SMTP message.", error);
		}
	}

	private String plainText(jakarta.mail.Part part) throws Exception {
		if (part.isMimeType("text/plain")) {
			return (String) part.getContent();
		}

		if (part.getContent() instanceof jakarta.mail.Multipart multipart) {
			for (int i = 0; i < multipart.getCount(); i++) {
				String text = plainText(multipart.getBodyPart(i));

				if (!text.isEmpty()) {
					return text;
				}
			}
		}

		return "";
	}
}
