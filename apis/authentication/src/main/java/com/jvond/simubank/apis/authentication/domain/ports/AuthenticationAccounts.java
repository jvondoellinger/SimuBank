package com.jvond.simubank.apis.authentication.domain.ports;

import reactor.core.publisher.Mono;
import java.util.UUID;

public interface AuthenticationAccounts {
    Mono<Registration> register(String email, String displayName, String password);
    Mono<Account> verifyCredentials(String email, String password);
    Mono<Account> find(UUID userId);

    record Account(UUID id, long version, boolean active, boolean emailPending) {}
    record Registration(UUID userId, String status, boolean verificationRequested) {}
}
