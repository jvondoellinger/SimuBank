package com.jvond.simubank.apis.clients.domain.ports;

import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import reactor.core.publisher.Mono;
import java.time.Instant;
import java.util.UUID;

public interface ClientRepository {
    Mono<Client> findByUser(UUID userId);

    Mono<Boolean> hasValidatedAddress(Address address, Instant cutoff);

    Mono<UUID> saveValidatedAddress(Address address, Instant verifiedAt);

    Mono<Void> insert(Client client, UUID addressId);

    Mono<Void> update(Client client, UUID addressId);

    Mono<Void> deleteByUser(UUID userId);
}
