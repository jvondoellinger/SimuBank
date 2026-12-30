package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Method;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment.Status;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy;
import com.jvond.simubank.apis.payments.domain.services.PaymentStrategies;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
import com.jvond.simubank.shared.money.Money;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.util.MultiValueMap;
import reactor.core.publisher.Mono;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class PaymentStrategiesTest {
	private final StripeSandboxGateway gateway = mock(StripeSandboxGateway.class);
	private final StripeCheckout checkout = new StripeCheckout(
		gateway,
		"https://example.com/ok",
		"https://example.com/cancel"
	);
	private final StripeCard card = new StripeCard(gateway, "pm_card_declined");
	private final List<PaymentStrategy> implementations = List.of(
		new CardStrategy(card, true, "pm_card_visa"),
		new CreditCardStrategy(card, true, "pm_card_credit"),
		new DebitCardStrategy(card, true, "pm_card_debit"),
		new ApplePayStrategy(checkout, true),
		new GooglePayStrategy(checkout, true),
		new DynamicCheckoutStrategy(checkout, true),
		new BoletoStrategy(checkout, true),
		new PixStrategy(checkout, new StripePix(gateway), true)
	);
	private final PaymentStrategies strategies = new PaymentStrategies(implementations);
	private final UUID id = UUID.randomUUID();
	private final Money amount = Money.brl(456);
	private final JsonMapper mapper = JsonMapper.builder().build();

	@Captor
	private ArgumentCaptor<MultiValueMap<String, String>> form;

	@Test
	void discoversOneDistinctSpringComponentPerMethodWithoutCredentials() {
		try (var context = new AnnotationConfigApplicationContext()) {
			context.getBeanFactory().setConversionService(ApplicationConversionService.getSharedInstance());
			TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context, "banking.payments.stripe.api-key=");
			context.scan(StripeSandboxGateway.class.getPackageName());
			context.refresh();
			var components = context.getBeansOfType(PaymentStrategy.class).values();
			var registered = new PaymentStrategies(List.copyOf(components));
			assertEquals(Method.values().length, components.stream().map(Object::getClass).distinct().count());
			assertTrue(registered.availability().values().stream().noneMatch(Boolean::booleanValue));
		}
	}

	@Test
	void requiresExactlyOneStrategyPerMethod() {
		var duplicates = new ArrayList<>(implementations);
		duplicates.add(implementations.getFirst());
		assertThrows(IllegalStateException.class, () -> new PaymentStrategies(duplicates));
		assertThrows(
			IllegalStateException.class,
			() -> new PaymentStrategies(implementations.subList(1, implementations.size()))
		);
	}

	@Test
	void availabilityRequiresBothProviderAndMethodConfiguration() {
		when(gateway.configured()).thenReturn(true);
		assertTrue(strategies.enabled(Method.PIX));
		assertFalse(new PixStrategy(checkout, new StripePix(gateway), false).enabled());
		assertFalse(new DebitCardStrategy(card, false, "pm_card_debit").enabled());
	}

	static Stream<Arguments> checkoutCases() {
		return Stream.of(
			Arguments.of(Method.PIX, List.of("card", "boleto")),
			Arguments.of(Method.BOLETO, List.of("card", "pix")),
			Arguments.of(Method.APPLE_PAY, List.of("pix", "boleto")),
			Arguments.of(Method.GOOGLE_PAY, List.of("pix", "boleto")),
			Arguments.of(Method.DYNAMIC_CHECKOUT, List.of("card"))
		);
	}

	@ParameterizedTest
	@MethodSource("checkoutCases")
	void delegatesEachCheckoutToItsOwnMethod(Method method, List<String> excluded) {
		var response = mapper.readTree("""
                {"livemode":false,"id":"cs_test_1","payment_intent":"pi_1","url":"https://example.com/pay"}
                """);
		when(gateway.post(eq("/checkout/sessions"), eq(id.toString()), any())).thenReturn(Mono.just(response));
		var result = strategies.start(
			new PaymentIntent(
				id,
				method,
				amount,
				null
			)
		).block();
		assertEquals(Status.REQUIRES_ACTION, result.status());
		assertEquals("cs_test_1", result.sessionId());
		assertEquals("pi_1", result.intentId());
		assertEquals("https://example.com/pay", result.actionUrl());
		verify(gateway).post(eq("/checkout/sessions"), eq(id.toString()), form.capture());
		var fields = form.getValue();
		assertEquals(excluded, fields.get("excluded_payment_method_types[]"));
		assertEquals(id.toString(), fields.getFirst("payment_intent_data[metadata][simubank_payment_id]"));
		assertEquals("brl", fields.getFirst("line_items[0][price_data][currency]"));
		assertEquals("456", fields.getFirst("line_items[0][price_data][unit_amount]"));
	}

	@Test
	void peerPixRequestsShareableInstructionsWithoutCreatingACheckoutSession() {
		var response = mapper.readTree("""
			{"livemode":false,"id":"pi_peer","amount":456,"currency":"brl","status":"requires_action",
			 "metadata":{"simubank_payment_id":"%s"},"next_action":{"pix_display_qr_code":{
			 "data":"pix-payload","image_url_png":"https://example.com/pix.png","expires_at":2000000000}}}
			""".formatted(id));
		when(gateway.post(eq("/payment_intents"), eq(id.toString()), any())).thenReturn(Mono.just(response));
		var result = strategies.start(
			new PaymentIntent(
				id,
				Method.PIX,
				amount,
				null,
				true
			)
		).block();

		assertEquals(Status.REQUIRES_ACTION, result.status());
		assertNull(result.sessionId());
		assertEquals("pix-payload", result.pix().copyPaste());
		assertEquals("https://example.com/pix.png", result.pix().qrCodeUrl());
		verify(gateway).post(eq("/payment_intents"), eq(id.toString()), form.capture());
		var fields = form.getValue();
		assertEquals("456", fields.getFirst("amount"));
		assertEquals("brl", fields.getFirst("currency"));
		assertEquals("true", fields.getFirst("confirm"));
		assertEquals(List.of("pix"), fields.get("allowed_payment_method_types[]"));
		assertEquals("pix", fields.getFirst("payment_method_data[type]"));
		assertEquals(id.toString(), fields.getFirst("metadata[simubank_payment_id]"));
	}

	static Stream<Arguments> cardCases() {
		return Stream.of(
			Arguments.of(Method.CARD, "pm_card_visa"),
			Arguments.of(Method.CREDIT_CARD, "pm_card_credit"),
			Arguments.of(Method.DEBIT_CARD, "pm_card_debit")
		);
	}

	@ParameterizedTest
	@MethodSource("cardCases")
	void usesTheSelectedTestCardAndSameIdempotencyKeyForRetries(Method method, String expected) {
		var response = mapper.readTree("""
                {"livemode":false,"id":"pi_1","status":"succeeded"}
                """);
		when(gateway.post(eq("/payment_intents"), eq(id.toString()), any())).thenReturn(Mono.just(response));
		var pending = strategies.start(
			new PaymentIntent(
				id,
				method,
				amount,
				true
			)
		);
		verifyNoInteractions(gateway);
		assertEquals(Status.SUCCEEDED, pending.block().status());
		assertEquals("pi_1", pending.block().intentId());
		verify(gateway, times(2)).post(eq("/payment_intents"), eq(id.toString()), form.capture());
		assertEquals(form.getAllValues().getFirst(), form.getAllValues().getLast());
		var fields = form.getValue();
		assertEquals("456", fields.getFirst("amount"));
		assertEquals("brl", fields.getFirst("currency"));
		assertEquals("true", fields.getFirst("confirm"));
		assertEquals(expected, fields.getFirst("payment_method"));
		assertEquals(id.toString(), fields.getFirst("metadata[simubank_payment_id]"));
	}

	@ParameterizedTest
	@EnumSource(value = Method.class, names = {"CARD", "CREDIT_CARD", "DEBIT_CARD"})
	void preservesDeclinedOutcomeAndErrorCode(Method method) {
		var response = mapper.readTree("""
                {"error":{"code":"card_declined","payment_intent":{"livemode":false,"id":"pi_2"}}}
                """);
		when(gateway.post(anyString(), anyString(), any())).thenReturn(Mono.just(response));
		var result = strategies.start(
			new PaymentIntent(
				id,
				method,
				amount,
				false
			)
		).block();
		assertEquals(Status.FAILED, result.status());
		assertEquals("card_declined", result.errorCode());
		assertEquals("pi_2", result.intentId());
		verify(gateway).post(anyString(), anyString(), form.capture());
		assertEquals("pm_card_declined", form.getValue().getFirst("payment_method"));
	}

	@Test
	void rejectsInvalidStartsAndLiveResponses() {
		assertThrows(
			IllegalArgumentException.class,
			() -> new PaymentIntent(
				id,
				Method.CARD,
				amount,
				null
			)
		);
		assertThrows(
			IllegalArgumentException.class,
			() -> new PaymentIntent(
				id,
				Method.BOLETO,
				amount,
				true
			)
		);
		assertThrows(IllegalArgumentException.class, () -> new CardStrategy(card, true, "arbitrary_token"));
		var live = mapper.readTree("""
                {"livemode":true}
                """);
		when(gateway.post(anyString(), anyString(), any())).thenReturn(Mono.just(live));
		assertThrows(
			IllegalStateException.class,
			() -> strategies.start(
				new PaymentIntent(
					id,
					Method.PIX,
					amount,
					null
				)
			).block()
		);
		assertThrows(
			IllegalStateException.class,
			() -> strategies.start(
				new PaymentIntent(
					id,
					Method.CARD,
					amount,
					false
				)
			).block()
		);
	}
}
