package com.jvond.simubank.shared.identity;

import reactor.core.publisher.Mono;
import java.util.UUID;

public interface VerifiedContactLookup {
    Mono<Contact> findVerifiedContact(UUID userId);

    record Contact(String email, long version) {
        @Override
        public String toString() {
            return "Contact[redacted]";
        }
    }
}
