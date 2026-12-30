package com.jvond.simubank.apis.clients.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.domain.ports.ClientRepository;
import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import com.jvond.simubank.apis.clients.domain.valueobjects.Cpf;
import com.jvond.simubank.shared.identity.CpfOwnerLookup;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
final class R2dbcClientAdapter implements ClientRepository, CpfOwnerLookup {
	private final R2dbcClientRepository data;
	private final R2dbcEntityTemplate template;

	R2dbcClientAdapter(R2dbcClientRepository data, R2dbcEntityTemplate template) {
		this.data = data;
		this.template = template;
	}

	@Override
	public Mono<UUID> ownerOfCpf(String cpf) {
		return Mono.fromCallable(() -> new Cpf(cpf))
			.onErrorResume(IllegalArgumentException.class, error -> Mono.empty())
			.flatMap(value -> data.findByCpf(value.value()))
			.map(ClientRow::userId);
	}

	@Override
	public Mono<Client> findByUser(UUID userId) {
		return data.details(userId)
			.map(ClientDetails::toDomain);
	}

	@Override
	public Mono<Boolean> hasValidatedAddress(Address address, Instant cutoff) {
		return data.validatedAddress(
			address.postalCode(),
			address.street(),
			address.number(),
			address.complement(),
			address.neighborhood(),
			address.city(),
			address.state(),
			cutoff
		)
			.hasElement();
	}

	@Override
	public Mono<UUID> saveValidatedAddress(Address address, Instant verifiedAt) {
		return data.saveAddress(
			UUID.randomUUID(),
			address.postalCode(),
			address.street(),
			address.number(),
			address.complement(),
			address.neighborhood(),
			address.city(),
			address.state(),
			verifiedAt
		);
	}

	@Override
	public Mono<Void> insert(Client client, UUID addressId) {
		return template.insert(
			new ClientRow(
				client.id(),
				client.userId(),
				client.cpf()
					.value(),
				client.fullName(),
				client.birthDate(),
				addressId
			)
		)
			.then();
	}

	@Override
	public Mono<Void> update(Client client, UUID addressId) {
		return data.lockAddress(client.id())
			.switchIfEmpty(Mono.error(new IllegalStateException("CLIENT_NOT_FOUND")))
			.flatMap(
				previous -> data.updateProfile(
					client.id(),
					client.userId(),
					client.fullName(),
					client.birthDate(),
					addressId
				)
					.then(previous.equals(addressId) ? Mono.empty() : data.deleteUnusedAddress(previous))
			);
	}

	@Override
	public Mono<Void> deleteByUser(UUID userId) {
		return data.remove(userId)
			.flatMap(data::deleteUnusedAddress);
	}
}
