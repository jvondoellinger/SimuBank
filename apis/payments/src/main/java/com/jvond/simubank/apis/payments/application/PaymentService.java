package com.jvond.simubank.apis.payments.application;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment.*;
import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.ports.*;
import com.jvond.simubank.apis.payments.domain.services.PaymentStrategies;
import com.jvond.simubank.apis.payments.domain.valueobjects.PaymentIntent;
import com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge;
import com.jvond.simubank.apis.payments.domain.valueobjects.ProviderRetryPolicy;
import com.jvond.simubank.shared.accounts.AccountLedger.Operation;
import com.jvond.simubank.shared.accounts.AccountLedger;
import com.jvond.simubank.shared.events.*;
import com.jvond.simubank.shared.identity.*;
import com.jvond.simubank.shared.money.Money;
import com.jvond.simubank.shared.observability.OperationTelemetry;
import com.jvond.simubank.shared.payments.ActualPaymentMethod;
import com.jvond.simubank.shared.payments.PaymentDirection;
import com.jvond.simubank.shared.payments.PaymentMethod;
import com.jvond.simubank.shared.payments.PaymentStatus;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

@Service
public final class PaymentService {
	private static final Logger LOG = LoggerFactory.getLogger(PaymentService.class);
	private final PaymentRepository payments;
	private final AccountLedger ledger;
	private final DomainEvents events;
	private final PaymentProvider stripe;
	private final TransactionalOperator tx;
	private final UserLifecycleLock lifecycle;
	private final AccountIdentityLookup identities;
	private final PaymentStrategies strategies;
	private final SecureRandom random = new SecureRandom();
	private final long minimum, maximum;
	private final Duration lease, retry, timeout;
	private final int batchSize;
	private final ProviderRetryPolicy retryPolicy;

	PaymentService(
		PaymentRepository payments,
		AccountLedger ledger,
		DomainEvents events,
		PaymentProvider stripe,
		ReactiveTransactionManager manager,
		List<PaymentStrategy> strategies,
		UserLifecycleLock lifecycle,
		AccountIdentityLookup identities,
		@Value("${banking.payments.minimum-amount:100}") long minimum,
		@Value("${banking.payments.maximum-amount:99999999}") long maximum,
		@Value("${banking.payments.worker.lease:2m}") Duration lease,
		@Value("${banking.payments.worker.retry:15s}") Duration retry,
		@Value("${banking.payments.worker.timeout:45s}") Duration timeout,
		@Value("${banking.payments.worker.max-attempts:20}") int maxAttempts,
		@Value("${banking.payments.worker.max-retry-age:20h}") Duration maxRetryAge,
		@Value("${banking.payments.worker.batch-size:10}") int batchSize
	) {
		this.payments = payments;
		this.ledger = ledger;
		this.events = events;
		this.stripe = stripe;
		this.tx = TransactionalOperator.create(manager);
		this.lifecycle = lifecycle;
		this.identities = identities;
		this.strategies = new PaymentStrategies(strategies);
		this.minimum = minimum;
		this.maximum = maximum;
		this.lease = lease;
		this.retry = retry;
		this.timeout = timeout;
		this.retryPolicy = new ProviderRetryPolicy(maxAttempts, maxRetryAge);
		this.batchSize = batchSize;

		if (minimum < 1 || maximum < minimum || lease.compareTo(timeout) <= 0 || maxAttempts < 1 || batchSize < 1
			|| retry.isNegative() || retry.isZero()) {
			throw new IllegalArgumentException("INVALID_PAYMENT_CONFIGURATION");
		}
	}

	public Map<Method, Boolean> methods() {
		return strategies.availability();
	}

	public Mono<Payment> get(UUID user, UUID id) {
		return payments.get(id)
			.filter(p -> p.pix() == null ? p.userId().equals(user) : p.pix().canAccess(user, p.userId()));
	}

	public Mono<Payment> createPix(
		UUID actor,
		UUID id,
		UUID destination,
		long amount,
		String description
	) {
		String label = description == null || description.isBlank() ? "Pix" : description;
		Mono<UUID> recipient = destination == null
			? Mono.just(actor)
			: ledger.ownerOf(destination)
				.filter(owner -> !actor.equals(owner))
				.switchIfEmpty(Mono.error(new IllegalArgumentException("INVALID_PIX_DESTINATION")));
		PixCharge pix = new PixCharge(
			destination == null ? null : actor,
			null,
			null,
			null
		);

		return ledger.hasAccount(actor)
			.filter(Boolean::booleanValue)
			.switchIfEmpty(Mono.error(new IllegalArgumentException("BANK_ACCOUNT_NOT_FOUND")))
			.then(recipient)
			.flatMap(
				owner -> create(
					owner,
					id,
					Method.PIX,
					Direction.DEPOSIT,
					amount,
					label,
					pix
				)
			);
	}

	public Mono<Payment> create(
		UUID user,
		UUID id,
		Method method,
		Direction direction,
		long amount,
		String description
	) {
		return create(
			user,
			id,
			method,
			direction,
			amount,
			description,
			null
		);
	}

	private Mono<Payment> create(
		UUID user,
		UUID id,
		Method method,
		Direction direction,
		long amount,
		String description,
		PixCharge pix
	) {
		return Mono.defer(() -> {
			if (id == null || method == null || direction == null || description == null || amount < minimum
				|| amount > maximum) {
				return Mono.error(new IllegalArgumentException("INVALID_PAYMENT_REQUEST"));
			}

			Instant now = Instant.now();
			Payment candidate = new Payment(
				id,
				user,
				method,
				direction,
				amount,
				description,
				Status.PENDING,
				null,
				null,
				null,
				null,
				null,
				0,
				0,
				now,
				now,
				pix
			);

			return tx.transactional(lockParticipants(user, pix).then(payments.insert(candidate)).flatMap(inserted -> {
				if (!inserted) {
					return payments.lock(id)
						.filter(
							p -> p.matches(
								user,
								method,
								direction,
								amount,
								description
							) && (pix == null
								? p.pix() == null
								: p.pix() != null && Objects.equals(pix.senderId(), p.pix().senderId()))
						)
						.switchIfEmpty(Mono.error(new IllegalArgumentException("PAYMENT_IDEMPOTENCY_CONFLICT")));
				}

				if (!strategies.enabled(method)) {
					return Mono.error(new IllegalArgumentException("PAYMENT_METHOD_UNAVAILABLE"));
				}

				return ledger.hasAccount(user).flatMap(hasAccount -> {
					if (!hasAccount) {
						return Mono.error(new IllegalArgumentException("BANK_ACCOUNT_NOT_FOUND"));
					}

					Mono<Void> reservation = direction == Direction.PURCHASE
						? ledger.apply(
							user,
							id,
							Operation.RESERVE,
							Money.brl(amount)
						)
						: Mono.empty();

					return reservation.then(
						Mono.defer(
							() -> method.simulatedCard()
								? payments.selectCardOutcome(user, random.nextBoolean())
									.flatMap(expected -> payments.storeCardOutcome(id, expected))
								: Mono.just(candidate)
						)
					).flatMap(p -> publish(p).thenReturn(p));
				});
			}))
				.doOnSuccess(
					p -> LOG.info(
						"Payment request accepted id={} method={} status={}",
						p.id(),
						p.method(),
						p.status()
					)
				);
		});
	}

	private Mono<Void> lockParticipants(UUID owner, PixCharge pix) {
		if (pix == null || pix.senderId() == null) {
			return lockActive(owner);
		}

		UUID sender = pix.senderId();
		// Use a stable order for simultaneous sends in opposite directions.
		return sender.compareTo(owner) < 0
			? lockActive(sender).then(lockActive(owner))
			: lockActive(owner).then(lockActive(sender));
	}

	private Mono<Void> lockActive(UUID user) {
		return lifecycle.acquire(user)
			.then(identities.find(user))
			.filter(AccountIdentityLookup.Account::active)
			.switchIfEmpty(Mono.error(new IllegalArgumentException("ACCOUNT_INACTIVE")))
			.then();
	}

	public Mono<Payment> cancelPix(UUID actor, UUID id) {
		return tx.transactional(
			payments.lock(id)
				.filter(p -> p.pix() != null && p.pix().canAccess(actor, p.userId()))
				.switchIfEmpty(Mono.error(new IllegalArgumentException("PIX_NOT_FOUND")))
				.flatMap(p -> {
					if (p.status() == Status.CANCELED || p.status() == Status.EXPIRED) {
						return Mono.just(p);
					}

					if (p.status() != Status.PENDING && p.status() != Status.REQUIRES_ACTION) {
						return Mono.error(new IllegalArgumentException("PIX_NOT_CANCELABLE"));
					}

					return closePix(p, p.pix().expired(Instant.now()) ? Status.EXPIRED : Status.CANCELED);
				})
		);
	}

	@Scheduled(fixedDelayString = "${banking.payments.pix.expiry-interval:30s}")
	Mono<Void> expirePix() {
		return Mono.defer(
			() -> payments.expiredPix(batchSize)
				.concatMap(
					id -> tx.transactional(
						payments.lock(id)
							.filter(p -> p.status().awaitingSettlement() && p.pix().expired(Instant.now()))
							.flatMap(p -> closePix(p, Status.EXPIRED))
					)
				)
				.then()
		);
	}

	private Mono<Payment> closePix(Payment p, Status status) {
		return change(
			p,
			status,
			p.actualMethod(),
			p.intentId(),
			null,
			null,
			0
		).flatMap(
			updated -> p.intentId() == null ? Mono.just(updated) : cleanup(p.intentId()).thenReturn(updated)
		);
	}

	private Mono<Void> cleanup(String intent) {
		return tx.transactional(
			events.publish(
				new SandboxPaymentCleanupRequested(
					UUID.randomUUID(),
					Instant.now(),
					intent,
					null
				)
			)
		);
	}

	public Mono<Payment> requestRefund(UUID user, UUID id) {
		return tx.transactional(
			lifecycle.acquire(user)
				.then(
					identities.find(user)
						.filter(owner -> owner.active())
						.switchIfEmpty(Mono.error(new IllegalArgumentException("ACCOUNT_INACTIVE")))
				)
				.then(payments.lock(id))
				.filter(p -> p.userId().equals(user))
				.switchIfEmpty(Mono.error(new IllegalArgumentException("PAYMENT_NOT_FOUND")))
				.flatMap(p -> {
					if (p.status() == Status.REFUND_PENDING || p.status() == Status.REFUNDED) {
						return Mono.just(p);
					}

					if (p.status() != Status.SUCCEEDED || (p.method() == Method.BOLETO || ActualPaymentMethod.of(
						PaymentMethod.BOLETO
					).equals(p.actualMethod())) || p.intentId() == null) {
						return Mono.error(new IllegalArgumentException("PAYMENT_REFUND_UNAVAILABLE"));
					}

					Mono<Void> reservation = p.direction() == Direction.DEPOSIT
						? ledger.apply(
							user,
							refundReference(p.id()),
							Operation.RESERVE,
							Money.brl(p.amount())
						)
						: Mono.empty();

					return reservation.then(
						change(
							p,
							Status.REFUND_PENDING,
							p.actualMethod(),
							p.intentId(),
							p.sessionId(),
							null,
							p.refundedAmount()
						)
					);
				})
		);
	}

	@Scheduled(fixedDelayString = "${banking.payments.worker.interval:2s}")
	Mono<Void> process() {
		return Mono.defer(
			() -> reactor.core.publisher.Flux.range(0, batchSize)
				.concatMap(
					index -> payments.claim(lease).timeout(timeout).flatMap(this::processClaim).defaultIfEmpty(false),
					1
				)
				.takeUntil(processed -> !processed)
				.then()
		);
	}

	private Mono<Boolean> processClaim(PaymentRepository.Claim claim) {
		Payment p = claim.payment();
		LOG.info(
			"Payment worker started id={} status={} attempt={}",
			p.id(),
			p.status(),
			claim.attempts()
		);

		return Mono.defer(() -> {
			if (!retryPolicy.allows(p, claim.attempts(), Instant.now())) {
				return markReview(claim).thenReturn(true);
			}

			Mono<PaymentStrategy.ProviderResult> provider = p.status() == Status.REFUND_PENDING
				? stripe.refund(p)
				: strategies.start(
					new PaymentIntent(
						p.id(),
						p.method(),
						Money.brl(p.amount()),
						p.expectedSuccess(),
						p.pix() != null
					)
				);

			return OperationTelemetry.measure(
				"stripe",
				p.status() == Status.REFUND_PENDING ? "refund" : "start",
				() -> provider
			)
				.switchIfEmpty(Mono.error(new IllegalStateException("PAYMENT_PROVIDER_EMPTY_RESPONSE")))
				.flatMap(result -> {
					if (result.status() == Status.REFUND_PENDING) {
						return payments.retry(claim, retry).thenReturn(true);
					}

					Mono<Optional<ActualPaymentMethod>> actual = p.method().simulatedCard() && result
						.status() == Status.SUCCEEDED
							? stripe.resolveActualMethod(result.intentId())
								.map(Optional::of)
								.defaultIfEmpty(Optional.empty())
							: Mono.just(Optional.empty());

					return actual.flatMap(
						method -> tx.transactional(
							lifecycle.acquire(p.userId())
								.then(identities.find(p.userId()))
								.flatMap(owner -> payments.lock(p.id()))
								.filter(current -> current.version() == p.version())
								.flatMap(current -> applyProviderResult(current, result, method.orElse(null)))
						).map(Optional::of).defaultIfEmpty(Optional.empty()).flatMap(updated -> {
							if (updated.isEmpty() && p.pix() != null && result.intentId() != null) {
								return payments.get(p.id())
									.map(current -> current.status() == Status.CANCELED)
									.defaultIfEmpty(true)
									.flatMap(clean -> clean ? cleanup(result.intentId()) : Mono.empty());
							}

							if (updated.isPresent() || (result.sessionId() == null && result.intentId() == null)) {
								return Mono.empty();
							}

							return payments.get(p.id())
								.hasElement()
								.flatMap(
									exists -> exists
										? Mono.empty()
										: tx.transactional(
											events.publish(
												new SandboxPaymentCleanupRequested(
													UUID.randomUUID(),
													Instant.now(),
													result.intentId(),
													result.sessionId()
												)
											)
										)
								);
						}).thenReturn(true)
					)
						.doOnSuccess(
							ignored -> LOG.info(
								"Payment worker completed id={} providerStatus={} providerCode={}",
								p.id(),
								result.status(),
								safeProviderCode(result.errorCode())
							)
						);
				});
		}).timeout(timeout).onErrorResume(error -> {
			LOG.warn("Payment worker retry id={} errorType={}", p.id(), error.getClass().getSimpleName());
			return payments.retry(claim, retry).timeout(timeout).thenReturn(true);
		});
	}

	public Mono<Void> webhook(StripeEvent event) {
		if (event.target() == null || (event.paymentId() == null && event.intentId() == null)) {
			return Mono.empty();
		}

		Mono<Optional<ActualPaymentMethod>> actual = event.target() == Status.SUCCEEDED
			? stripe.resolveActualMethod(event.intentId()).map(Optional::of)
			: Mono.just(Optional.empty());
		Mono<Payment> lookup = event.paymentId() != null
			? payments.get(event.paymentId())
			: payments.lockByIntent(event.intentId());

		return lookup.flatMap(
			candidate -> actual.flatMap(
				method -> tx.transactional(
					lifecycle.acquire(candidate.userId())
						.then(identities.find(candidate.userId()))
						.flatMap(
							owner -> payments.lock(candidate.id())
								.flatMap(
									p -> applyWebhook(
										p,
										event,
										method,
										owner.active()
									)
								)
						)
				)
			)
		);
	}

	private Mono<Void> applyWebhook(
		Payment p,
		StripeEvent event,
		Optional<ActualPaymentMethod> method,
		boolean active
	) {
		validateWebhook(p, event);

		if (p.pix() != null) {
			// Only the worker binds the intent. Retry a success racing that write.
			if (p.status() == Status.PENDING) {
				if (event.target() == Status.SUCCEEDED) {
					return Mono.error(new IllegalStateException("PIX_INTENT_PENDING"));
				}

				return Mono.empty();
			}

			if (p.intentId() == null || !p.intentId().equals(event.intentId())) {
				return Mono.empty();
			}

			if (event.target() == Status.SUCCEEDED && (!ActualPaymentMethod.of(PaymentMethod.PIX)
				.equals(method.orElse(null)) || !"payment_intent.succeeded".equals(event.type()))) {
				return Mono.error(new IllegalArgumentException("INVALID_PIX_SETTLEMENT"));
			}

			if (p.status().awaitingSettlement() && (p.pix().expired(Instant.now()) || !active)) {
				return closePix(p, active ? Status.EXPIRED : Status.REVIEW_REQUIRED).then();
			}

			if (!p.status().awaitingSettlement() && p.status() != Status.SUCCEEDED && p
				.status() != Status.REFUND_PENDING && p.status() != Status.PARTIALLY_REFUNDED) {
				return Mono.empty();
			}

			if (p.status().awaitingSettlement() && event.target() == Status.REFUNDED) {
				return change(
					p,
					Status.REVIEW_REQUIRED,
					null,
					p.intentId(),
					null,
					null,
					0
				).then();
			}
		}

		return payments.registerEvent(event.id(), p.id()).flatMap(fresh -> {
			if (!fresh) {
				return Mono.empty();
			}

			LOG.info(
				"Verified Stripe event received eventId={} paymentId={} type={}",
				event.id(),
				p.id(),
				event.type()
			);

			if (event.target() == Status.REFUNDED) {
				if (p.status().awaitingSettlement()) {
					return transition(
						p,
						Status.SUCCEEDED,
						p.actualMethod(),
						event.intentId(),
						p.sessionId(),
						null
					)
						.flatMap(settled -> settleRefund(settled, event.refunded()))
						.then();
				}

				return settleRefund(p, event.refunded()).then();
			}

			if (event.target() == Status.DISPUTED || event.target() == Status.REVIEW_REQUIRED) {
				return change(
					p,
					event.target(),
					p.actualMethod(),
					p.intentId(),
					p.sessionId(),
					null,
					p.refundedAmount()
				).then();
			}

			if (p.pix() == null && !p.method().simulatedCard() && "payment_intent.payment_failed".equals(
				event.type()
			)) {
				return Mono.empty();
			}

			return transition(
				p,
				event.target(),
				method.orElse(p.actualMethod()),
				event.intentId() == null ? p.intentId() : event.intentId(),
				event.sessionId() == null ? p.sessionId() : event.sessionId(),
				event.target() == Status.REQUIRES_ACTION ? p.actionUrl() : null
			).then();
		});
	}

	private void validateWebhook(Payment p, StripeEvent event) {
		if (event.currency() != null && !Money.BRL.equals(event.currency())) {
			throw new IllegalArgumentException("STRIPE_CURRENCY_MISMATCH");
		}

		if (event.amount() >= 0 && event.target() != Status.DISPUTED && event.target() != Status.REVIEW_REQUIRED
			&& event.amount() != p.amount()) {
			throw new IllegalArgumentException("STRIPE_AMOUNT_MISMATCH");
		}

		if (event.paymentId() != null && !p.id().equals(event.paymentId())) {
			throw new IllegalArgumentException("STRIPE_PAYMENT_MISMATCH");
		}

		if (p.intentId() != null && event.intentId() != null && !p.intentId().equals(event.intentId())) {
			throw new IllegalArgumentException("STRIPE_INTENT_MISMATCH");
		}

		if (p.sessionId() != null && event.sessionId() != null && !p.sessionId().equals(event.sessionId())) {
			throw new IllegalArgumentException("STRIPE_SESSION_MISMATCH");
		}

		if (event.target() == Status.SUCCEEDED && (event.amount() != p.amount() || !Money.BRL.equals(event.currency())
			|| event.intentId() == null)) {
			throw new IllegalArgumentException("STRIPE_SETTLEMENT_DETAILS_REQUIRED");
		}
	}

	private Mono<Payment> markReview(PaymentRepository.Claim claim) {
		return tx.transactional(
			lifecycle.acquire(claim.payment().userId())
				.then(identities.find(claim.payment().userId()))
				.flatMap(owner -> payments.lock(claim.payment().id()))
				.filter(p -> p.version() == claim.payment().version())
				.flatMap(
					p -> change(
						p,
						Status.REVIEW_REQUIRED,
						p.actualMethod(),
						p.intentId(),
						p.sessionId(),
						null,
						p.refundedAmount()
					)
				)
		);
	}

	private Mono<Payment> applyProviderResult(
		Payment p,
		PaymentStrategy.ProviderResult result,
		ActualPaymentMethod confirmedMethod
	) {
		ActualPaymentMethod actual = confirmedMethod == null ? p.actualMethod() : confirmedMethod;
		String intent = result.intentId() == null ? p.intentId() : result.intentId();
		String session = result.sessionId() == null ? p.sessionId() : result.sessionId();

		if (p.status() == Status.REFUND_PENDING && result.status() == Status.REFUNDED) {
			return settleRefund(p, p.amount());
		}

		if (p.status() == Status.REFUND_PENDING && result.status() == Status.REVIEW_REQUIRED) {
			return change(
				p,
				Status.REVIEW_REQUIRED,
				actual,
				intent,
				session,
				null,
				p.refundedAmount()
			);
		}

		if (p.pix() != null && p.status() == Status.PENDING) {
			if (result.pix() != null) {
				return payments.storeInstructions(p.id(), result.pix())
					.then(
						transition(
							p,
							Status.REQUIRES_ACTION,
							null,
							intent,
							null,
							result.actionUrl()
						)
					);
			}

			Status status = result.status() == Status.FAILED ? Status.FAILED : Status.REVIEW_REQUIRED;

			return change(
				p,
				status,
				null,
				intent,
				null,
				null,
				0
			);
		}

		return transition(
			p,
			result.status(),
			actual,
			intent,
			session,
			result.actionUrl()
		);
	}

	private Mono<Payment> transition(
		Payment p,
		Status target,
		ActualPaymentMethod actual,
		String intent,
		String session,
		String url
	) {
		if (!p.status().awaitingSettlement()) {
			return Mono.just(p);
		}

		if (target == p.status() && Objects.equals(intent, p.intentId()) && Objects.equals(session, p.sessionId())
			&& Objects.equals(url, p.actionUrl())) {
			return Mono.just(p);
		}

		if (p.status() == Status.PROCESSING && target == Status.REQUIRES_ACTION) {
			return Mono.just(p);
		}

		Mono<Void> accounting = Mono.empty();

		if (target == Status.SUCCEEDED) {
			accounting = ledger.apply(
				p.userId(),
				p.id(),
				p.direction() == Direction.DEPOSIT ? Operation.DEPOSIT : Operation.CAPTURE,
				Money.brl(p.amount())
			);
		}

		if (p.direction() == Direction.PURCHASE && (target == Status.FAILED || target == Status.CANCELED)) {
			accounting = ledger.apply(
				p.userId(),
				p.id(),
				Operation.RELEASE,
				Money.brl(p.amount())
			);
		}

		return accounting.then(
			change(
				p,
				target,
				actual,
				intent,
				session,
				url,
				p.refundedAmount()
			)
		);
	}

	private Mono<Payment> settleRefund(Payment p, long totalRefunded) {
		if (totalRefunded <= p.refundedAmount()) {
			return Mono.just(p);
		}

		long delta = totalRefunded - p.refundedAmount();

		if (totalRefunded > p.amount()) {
			return Mono.error(new IllegalArgumentException("STRIPE_REFUND_AMOUNT_MISMATCH"));
		}

		Status target = totalRefunded == p.amount() ? Status.REFUNDED : Status.PARTIALLY_REFUNDED;
		UUID reference = UUID.nameUUIDFromBytes(
			("refund:" + p.id() + ":" + totalRefunded).getBytes(StandardCharsets.UTF_8)
		);
		Mono<Void> accounting;

		if (p.direction() == Direction.PURCHASE) {
			accounting = ledger.apply(
				p.userId(),
				reference,
				Operation.REFUND,
				Money.brl(delta)
			);
		} else if (p.status() == Status.REFUND_PENDING && totalRefunded == p.amount()) {
			accounting = ledger.apply(
				p.userId(),
				refundReference(p.id()),
				Operation.CAPTURE,
				Money.brl(p.amount())
			);
		} else
			accounting = ledger.apply(
				p.userId(),
				reference,
				Operation.REVERSE_DEPOSIT,
				Money.brl(delta)
			);

		return accounting.then(
			change(
				p,
				target,
				p.actualMethod(),
				p.intentId(),
				p.sessionId(),
				null,
				totalRefunded
			)
		);
	}

	private Mono<Payment> change(
		Payment p,
		Status status,
		ActualPaymentMethod actual,
		String intent,
		String session,
		String url,
		long refunded
	) {
		return payments.update(
			p,
			status,
			actual,
			intent,
			session,
			url,
			refunded
		)
			.flatMap(updated -> publish(updated).thenReturn(updated))
			.doOnSuccess(
				updated -> LOG.info(
					"Payment status updated id={} previous={} status={} version={}",
					updated.id(),
					p.status(),
					updated.status(),
					updated.version()
				)
			);
	}

	private Mono<Void> publish(Payment p) {
		return publishFor(p, p.userId(), PaymentDirection.valueOf(p.direction().name())).then(
			Mono.defer(
				() -> p.pix() == null || p.pix().senderId() == null
					? Mono.empty()
					: publishFor(p, p.pix().senderId(), PaymentDirection.EXTERNAL_OUT)
			)
		);
	}

	private Mono<Void> publishFor(Payment p, UUID participant, PaymentDirection direction) {
		return events.publish(
			new PaymentStatusChanged(
				UUID.randomUUID(),
				p.updatedAt(),
				p.id(),
				participant,
				PaymentMethod.valueOf(p.method().name()),
				ActualPaymentMethod.codeOf(p.actualMethod()),
				direction,
				p.amount(),
				p.refundedAmount(),
				PaymentStatus.valueOf(p.status().name()),
				p.version(),
				p.createdAt(),
				p.description()
			)
		);
	}

	private String safeProviderCode(String code) {
		return code != null && code.matches("[a-zA-Z0-9_]{1,80}") ? code : null;
	}

	private UUID refundReference(UUID id) {
		return UUID.nameUUIDFromBytes(("refund-reservation:" + id).getBytes(StandardCharsets.UTF_8));
	}

	@EventListener
	public void deleteUser(UserDeleted event) {
		tx.transactional(
			payments.findUnfinishedByUser(event.userId())
				.concatMap(
					p -> events.publish(
						new SandboxPaymentCleanupRequested(
							UUID.randomUUID(),
							Instant.now(),
							p.intentId(),
							p.sessionId()
						)
					)
				)
				.then(payments.deleteByUser(event.userId()))
		).block(timeout);
	}

	@EventListener
	public void cleanupSandbox(SandboxPaymentCleanupRequested event) {
		stripe.closeUnfinished(event.intentId(), event.sessionId(), event.eventId()).block(timeout);
	}

	@Bean
	static EventType sandboxCleanupType() {
		return new EventType("payment.sandbox-cleanup-requested.v1", SandboxPaymentCleanupRequested.class);
	}

	@Bean
	static EventType paymentStatusChangedEventType() {
		return new EventType("payment.status-changed.v1", PaymentStatusChanged.class);
	}
}
