package com.jvond.simubank.apis.accounts.application;

import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.apis.accounts.domain.ports.AccountRepository;
import com.jvond.simubank.shared.accounts.RecipientDirectory;
import com.jvond.simubank.shared.accounts.RecipientKey;
import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import com.jvond.simubank.shared.identity.CpfOwnerLookup;
import com.jvond.simubank.apis.accounts.domain.valueobjects.SimulatedPhone;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public final class AccountRecipientDirectory implements RecipientDirectory {
	private final AccountRepository accounts;
	private final AccountIdentityLookup identities;
	private final CpfOwnerLookup clients;

	public AccountRecipientDirectory(
		AccountRepository accounts,
		AccountIdentityLookup identities,
		CpfOwnerLookup clients
	) {
		this.accounts = accounts;
		this.identities = identities;
		this.clients = clients;
	}

	@Override
	public Mono<UUID> resolve(UUID sender, RecipientKey key) {
		if (key.type() == null || key.value() == null || key.value().isBlank() || key.value().length() > 254) {
			return Mono.error(new IllegalArgumentException("INVALID_RECIPIENT"));
		}

		String value = key.value().strip();
		Mono<UUID> owner = switch (key.type()) {
			case PHONE -> accounts.ownerOfPhone(new SimulatedPhone(value));
			case CPF -> clients.ownerOfCpf(value);
			case EMAIL -> identities.ownerOfVerifiedEmail(value);
		};

		return owner.filter(id -> !sender.equals(id))
			.flatMap(identities::find)
			.filter(AccountIdentityLookup.Account::active)
			.flatMap(account -> accounts.findByUser(account.id()))
			.map(BankAccount::id)
			.switchIfEmpty(Mono.error(new IllegalArgumentException("INVALID_RECIPIENT")));
	}
}
