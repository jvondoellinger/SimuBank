package com.jvond.simubank.apis.clients.application;

import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.domain.ports.*;
import com.jvond.simubank.apis.clients.domain.valueobjects.*;
import com.jvond.simubank.shared.events.*;
import com.jvond.simubank.shared.identity.VerifiedContactLookup;
import com.jvond.simubank.shared.identity.UserLifecycleLock;
import com.jvond.simubank.shared.email.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import java.time.*;
import java.util.UUID;

@Service
public final class ClientChangeService {
    private final ClientRepository clients;
    private final ClientChangeRepository changes;
    private final AddressValidator validator;
    private final VerifiedContactLookup contacts;
    private final ClientChangeCodes codes;
    private final EmailSender mail;
    private final DomainEvents events;
    private final TransactionalOperator tx;
    private final UserLifecycleLock lifecycle;
    private final Duration lifetime, window, interval;
    private final int maxRequests, maxAttempts;

    ClientChangeService(
        ClientRepository clients,
        ClientChangeRepository changes,
        AddressValidator validator,
        VerifiedContactLookup contacts,
        ClientChangeCodes codes,
        EmailSender mail,
        DomainEvents events,
        ReactiveTransactionManager manager,
        UserLifecycleLock lifecycle,
        @Value("${banking.clients.verification.lifetime:15m}") Duration lifetime,
        @Value("${banking.clients.verification.window:1h}") Duration window,
        @Value("${banking.clients.verification.minimum-interval:1m}") Duration interval,
        @Value("${banking.clients.verification.max-requests:3}") int maxRequests,
        @Value("${banking.clients.verification.max-attempts:5}") int maxAttempts) {
        this.clients = clients;
        this.changes = changes;
        this.validator = validator;
        this.contacts = contacts;
        this.codes = codes;
        this.mail = mail;
        this.events = events;
        this.tx = TransactionalOperator.create(manager);
        this.lifecycle = lifecycle;
        this.lifetime = lifetime;
        this.window = window;
        this.interval = interval;
        this.maxRequests = maxRequests;
        this.maxAttempts = maxAttempts;
        if (lifetime.isNegative() || lifetime.isZero() || window.isNegative() || window.isZero()
            || interval.isNegative() || maxRequests < 1 || maxAttempts < 1)
            throw new IllegalArgumentException("INVALID_CLIENT_VERIFICATION_CONFIGURATION");
    }

    public Mono<UUID> request(UUID userId, ClientChange requested) {
        return clients.findByUser(userId)
            .switchIfEmpty(Mono.error(new IllegalArgumentException("CLIENT_NOT_FOUND")))
            .flatMap(current -> {
                Client proposed = new Client(current.id(), userId, current.cpf(),
                    requested.fullName() == null ? current.fullName() : requested.fullName(),
                    requested.birthDate() == null ? current.birthDate() : requested.birthDate(),
                    requested.address() == null ? current.address() : requested.address());
                proposed.validateAge(LocalDate.now(ZoneOffset.UTC));
                if (proposed.equals(current))
                    return Mono.error(new IllegalArgumentException("NO_CLIENT_CHANGE"));
                Mono<Void> addressValidation = proposed.address().equals(current.address())
                    ? Mono.empty()
                    : validator.validate(proposed.address());
                return addressValidation.then(contacts.findVerifiedContact(userId))
                    .switchIfEmpty(Mono.error(new IllegalArgumentException("VERIFIED_CONTACT_REQUIRED")))
                    .flatMap(contact -> {
                        Instant now = Instant.now();
                        UUID requestId = UUID.randomUUID();
                        var pending = new ClientChangeRepository.Pending(requestId, current.id(), userId,
                            contact.version(),
                            new ClientChange(proposed.fullName(), proposed.birthDate(), proposed.address()), now,
                            now.plus(lifetime), 0);
                        return tx.transactional(lifecycle.acquire(userId)
                            .then(contacts.findVerifiedContact(userId)
                                .filter(latest -> latest.version() == contact.version())
                                .switchIfEmpty(Mono.error(new IllegalArgumentException("CLIENT_CHANGE_STALE"))))
                            .then(changes.acquireRequest(current.id(), now, window, maxRequests, interval))
                            .flatMap(allowed -> allowed
                                ? changes.replace(pending)
                                : Mono.error(new IllegalArgumentException("CLIENT_CHANGE_RATE_LIMIT")))
                            .then(events.publish(new ClientChangeRequested(UUID.randomUUID(), now, requestId,
                                current.id(), userId, contact.version())))
                            .thenReturn(requestId));
                    });
            });
    }

    public Mono<Void> confirm(UUID userId, UUID requestId, String code) {
        return tx
            .transactional(lifecycle.acquire(userId).then(changes.lock(userId, requestId)).flatMap(pending -> {
                if (pending.expiresAt().isBefore(Instant.now()))
                    return changes.remove(requestId).thenReturn("CLIENT_CODE_EXPIRED");
                if (pending.attempts() >= maxAttempts)
                    return Mono.just("CLIENT_CODE_ATTEMPTS_EXCEEDED");
                if (!codes.matches(requestId, code))
                    return changes.failedAttempt(requestId).thenReturn("CLIENT_CODE_INVALID");
                return contacts.findVerifiedContact(userId)
                    .filter(contact -> contact.version() == pending.contactVersion())
                    .flatMap(contact -> clients.findByUser(userId).flatMap(current -> {
                        Client updated = new Client(current.id(), userId, current.cpf(),
                            pending.proposed().fullName(), pending.proposed().birthDate(),
                            pending.proposed().address());
                        updated.validateAge(LocalDate.now(ZoneOffset.UTC));
                        return clients
                            .saveValidatedAddress(updated.address(),
                                updated.address().equals(current.address()) ? Instant.EPOCH : pending.createdAt())
                            .flatMap(id -> clients.update(updated, id))
                            .then(changes.remove(requestId))
                            .then(events.publish(
                                new ClientChanged(UUID.randomUUID(), Instant.now(), current.id(), userId)))
                            .thenReturn("OK");
                    }))
                    .switchIfEmpty(changes.remove(requestId).thenReturn("CLIENT_CHANGE_STALE"));
            }).defaultIfEmpty("CLIENT_CHANGE_NOT_FOUND"))
            .flatMap(
                result -> "OK".equals(result) ? Mono.empty() : Mono.error(new IllegalArgumentException(result)));
    }

    @EventListener
    public void sendCode(ClientChangeRequested event) {
        changes.isPending(event.userId(), event.requestId(), Instant.now())
            .filter(Boolean::booleanValue)
            .flatMap(pending -> contacts.findVerifiedContact(event.userId()))
            .filter(contact -> contact.version() == event.contactVersion())
            .flatMap(contact -> mail
                .send(new EmailMessage(contact.email(), "SimuBank - confirmação de alteração cadastral",
                    "Seu código de confirmação é " + codes.code(event.requestId())
                        + ". Use-o somente no SimuBank.")))
            .block(Duration.ofSeconds(30));
    }

    @Scheduled(fixedDelayString = "${banking.clients.verification.cleanup-interval:1h}")
    void cleanExpired() {
        changes.removeExpired(Instant.now()).block(Duration.ofSeconds(30));
    }

    @Bean
    static EventType clientChangeRequestedEventType() {
        return new EventType("client.change-requested.v1", ClientChangeRequested.class);
    }

    @Bean
    static EventType clientChangedEventType() {
        return new EventType("client.changed.v1", ClientChanged.class);
    }
}
