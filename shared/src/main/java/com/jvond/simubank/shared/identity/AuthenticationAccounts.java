package com.jvond.simubank.shared.identity;

import reactor.core.publisher.Mono;
import java.util.UUID;

public interface AuthenticationAccounts {
    Mono<Registration> register(String email, String displayName, String password);
    // Empty means credentials were not accepted. No credential hash leaves the account owner.
    Mono<Account> verifyCredentials(String email, String password);
    Mono<Account> find(UUID userId);

    record Account(UUID id, long version, boolean active, boolean emailPending) {}
    record Registration(UUID userId, String status, boolean verificationRequested) {}
}
