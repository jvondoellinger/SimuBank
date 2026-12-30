package com.jvond.simubank.apis.accounts.application;

import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.apis.accounts.domain.ports.AccountRepository;
import com.jvond.simubank.shared.accounts.RecipientDirectory;
import com.jvond.simubank.shared.accounts.RecipientKey;
import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import com.jvond.simubank.shared.identity.CpfOwnerLookup;
import com.jvond.simubank.shared.accounts.CpfKey;
import com.jvond.simubank.shared.accounts.EmailKey;
import com.jvond.simubank.shared.accounts.PhoneKey;
import com.jvond.simubank.shared.accounts.RandomKey;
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
	public Mono<UUID> resolve(UUID sender, RecipientKey<?> key) {
		return findOwner(key)
			.filter(id -> !sender.equals(id))
			.flatMap(identities::find)
			.filter(AccountIdentityLookup.Account::active)
			.flatMap(account -> accounts.findByUser(account.id()))
			.map(BankAccount::id)
			.switchIfEmpty(Mono.error(new IllegalArgumentException("INVALID_RECIPIENT")));
	}

	private Mono<UUID> findOwner(RecipientKey<?> key) {
		if (key instanceof CpfKey cpf) {
			return clients.ownerOfCpf(cpf.value());
		}

		if (key instanceof EmailKey email) {
			return identities.ownerOfVerifiedEmail(email.value());
		}

		if (key instanceof PhoneKey phone) {
			return accounts.ownerOfPhone(phone);
		}

		if (key instanceof RandomKey random) {
			return accounts.ownerOfRandomKey(random);
		}

		return Mono.error(new IllegalArgumentException("INVALID_RECIPIENT"));
	}
}
