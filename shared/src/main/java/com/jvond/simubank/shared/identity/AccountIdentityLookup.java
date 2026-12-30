package com.jvond.simubank.shared.identity;

import reactor.core.publisher.Mono;
import java.util.UUID;

public interface AccountIdentityLookup {
	// Empty means credentials were not accepted. No credential hash leaves the account owner.
	Mono<Account> verifyCredentials(String email, String password);

	Mono<Account> find(UUID userId);

	Mono<UUID> ownerOfVerifiedEmail(String email);

	record Account(
		UUID id,
		long version,
		boolean active,
		boolean emailPending
	) {
	}
}
