package com.jvond.simubank.apis.users.application.features.processdeletions;

import com.jvond.simubank.apis.users.application.dispatch.UserCommandDispatcher;
import com.jvond.simubank.apis.users.application.exceptionhandlers.UserApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QStashDeletionWebhookVerifierTest {
	private static final String CURRENT = "current-signing-key-for-test-only-1234";
	private static final String NEXT = "next-signing-key-for-test-only-567890";
	private static final String URL = "https://simubank.example.invalid/internal/users/deletions/process";
	private static final String PATH = "/internal/users/deletions/process";
	private static final byte[] BODY = "{\"batchSize\":500}".getBytes(StandardCharsets.UTF_8);
	private static final JsonMapper JSON = JsonMapper.builder().build();
	private final QStashDeletionWebhookVerifier verifier = new QStashDeletionWebhookVerifier(
		CURRENT,
		NEXT,
		URL,
		JSON
	);

	@Test
	void acceptsCurrentAndNextKeyIncludingEmptyBody() throws Exception {
		assertTrue(
			verifier.verify(
				sign(
					CURRENT,
					BODY,
					URL,
					"Upstash",
					60,
					-60
				),
				BODY
			)
		);
		assertTrue(
			verifier.verify(
				sign(
					NEXT,
					BODY,
					URL,
					"Upstash",
					60,
					-60
				),
				BODY
			)
		);
		byte[] empty = new byte[0];
		assertTrue(
			verifier.verify(
				sign(
					NEXT,
					empty,
					URL,
					"Upstash",
					60,
					-60
				),
				empty
			)
		);
	}

	@Test
	void rejectsTamperingWrongKeyUrlIssuerExpiredOrFutureSignature() throws Exception {
		assertFalse(
			verifier.verify(
				sign(
					CURRENT,
					BODY,
					URL,
					"Upstash",
					60,
					-60
				),
				new byte[0]
			)
		);
		assertFalse(
			verifier.verify(
				sign(
					"wrong-key",
					BODY,
					URL,
					"Upstash",
					60,
					-60
				),
				BODY
			)
		);
		assertFalse(
			verifier.verify(
				sign(
					CURRENT,
					BODY,
					"https://other.example.invalid",
					"Upstash",
					60,
					-60
				),
				BODY
			)
		);
		assertFalse(
			verifier.verify(
				sign(
					CURRENT,
					BODY,
					URL,
					"other",
					60,
					-60
				),
				BODY
			)
		);
		assertFalse(
			verifier.verify(
				sign(
					CURRENT,
					BODY,
					URL,
					"Upstash",
					-1,
					-60
				),
				BODY
			)
		);
		assertFalse(
			verifier.verify(
				sign(
					CURRENT,
					BODY,
					URL,
					"Upstash",
					120,
					60
				),
				BODY
			)
		);
		assertFalse(verifier.verify("invalid.signature", BODY));
		assertFalse(verifier.verify("..", BODY));
		assertFalse(
			new QStashDeletionWebhookVerifier(
				"",
				NEXT,
				URL,
				JSON
			).verify(
				sign(
					NEXT,
					BODY,
					URL,
					"Upstash",
					60,
					-60
				),
				BODY
			)
		);
	}

	@Test
	void endpointRequiresSignatureBeforeDispatchAndUsesExactRawBody() throws Exception {
		var commands = mock(UserCommandDispatcher.class);
		var client = WebTestClient.bindToController(new ProcessDeletionsEndpoint(commands, verifier, JSON))
			.controllerAdvice(new UserApiExceptionHandler())
			.build();
		client.post()
			.uri(PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.bodyValue(BODY)
			.exchange()
			.expectStatus()
			.isUnauthorized();
		client.post()
			.uri(PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.header(
				"Upstash-Signature",
				sign(
					CURRENT,
					new byte[0],
					URL,
					"Upstash",
					60,
					-60
				)
			)
			.bodyValue(BODY)
			.exchange()
			.expectStatus()
			.isUnauthorized();
		verifyNoInteractions(commands);
		when(commands.handle(new ProcessDeletionsCommand(500))).thenReturn(
			Mono.just(
				new ProcessDeletionsResult(
					1,
					1,
					0,
					0,
					false
				)
			)
		);
		client.post()
			.uri(PATH)
			.contentType(MediaType.APPLICATION_JSON)
			.header(
				"Upstash-Signature",
				sign(
					NEXT,
					BODY,
					URL,
					"Upstash",
					60,
					-60
				)
			)
			.bodyValue(BODY)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.deleted")
			.isEqualTo(1);
		verify(commands).handle(new ProcessDeletionsCommand(500));
	}

	private static String sign(
		String key,
		byte[] body,
		String url,
		String issuer,
		long expiresIn,
		long validFrom
	)
		throws Exception {
		var encoder = Base64.getUrlEncoder().withoutPadding();
		long now = Instant.now().getEpochSecond();
		String header = encoder.encodeToString(
			JSON.writeValueAsBytes(
				Map.of(
					"alg",
					"HS256",
					"typ",
					"JWT"
				)
			)
		);
		String claims = encoder.encodeToString(
			JSON.writeValueAsBytes(
				Map.of(
					"iss",
					issuer,
					"sub",
					url,
					"exp",
					now + expiresIn,
					"nbf",
					now + validFrom,
					"body",
					encoder.encodeToString(MessageDigest.getInstance("SHA-256").digest(body))
				)
			)
		);
		String message = header + "." + claims;
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
		return message + "." + encoder.encodeToString(mac.doFinal(message.getBytes(StandardCharsets.US_ASCII)));
	}
}
