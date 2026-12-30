package com.jvond.simubank.apis.clients.application;

import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.domain.ports.*;
import com.jvond.simubank.apis.clients.domain.valueobjects.*;
import com.jvond.simubank.shared.events.*;
import com.jvond.simubank.shared.identity.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import java.time.*;
import java.util.UUID;

@Service
public final class ClientService {
    private final ClientRepository clients;
    private final AddressValidator validator;
    private final DomainEvents events;
    private final TransactionalOperator tx;
    private final UserLifecycleLock lifecycle;
    private final AccountIdentityLookup identities;
    private final Duration validationLifetime;

    ClientService(
        ClientRepository clients,
        AddressValidator validator,
        DomainEvents events,
        ReactiveTransactionManager manager,
        UserLifecycleLock lifecycle,
        AccountIdentityLookup identities,
        @Value("${banking.clients.address-validation-lifetime:30d}") Duration validationLifetime) {
        this.clients = clients;
        this.validator = validator;
        this.events = events;
        this.tx = TransactionalOperator.create(manager);
        this.validationLifetime = validationLifetime;
        this.lifecycle = lifecycle;
        this.identities = identities;
    }

    public Mono<Client> create(UUID userId, String cpf, String name, LocalDate birth, Address address) {
        return Mono.defer(() -> {
            Client client = new Client(UUID.randomUUID(), userId, new Cpf(cpf), name, birth, address);
            client.validateAge(LocalDate.now(ZoneOffset.UTC));
            Instant now = Instant.now();
            return clients.findByUser(userId).hasElement().flatMap(exists -> {
                if (exists)
                    return Mono.error(new IllegalStateException("CLIENT_ALREADY_EXISTS"));
                return clients.hasValidatedAddress(address, now.minus(validationLifetime)).flatMap(cached -> {
                    if (cached)
                        return Mono.just(now.minus(validationLifetime));
                    return validator.validate(address).thenReturn(Instant.now());
                })
                    .flatMap(verified -> tx.transactional(lifecycle.acquire(userId)
                        .then(identities.find(userId)
                            .filter(owner -> owner.active())
                            .switchIfEmpty(Mono.error(new IllegalArgumentException("ACCOUNT_INACTIVE"))))
                        .then(clients.saveValidatedAddress(address, verified))
                        .flatMap(id -> clients.insert(client, id))
                        .then(events
                            .publish(new ClientCreated(UUID.randomUUID(), Instant.now(), client.id(), userId)))
                        .thenReturn(client)));
            });
        });
    }

    public Mono<Client> get(UUID userId) {
        return clients.findByUser(userId);
    }

    @Bean
    static EventType clientCreatedEventType() {
        return new EventType("client.created.v1", ClientCreated.class);
    }
}
