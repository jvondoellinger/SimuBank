package com.jvond.simubank.apis.users.application.services;

import com.jvond.simubank.apis.users.domain.exceptions.UserAccessDeniedException;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import java.util.UUID;

class UserAuthorizationTest {
    @Test
    void ownerAndAdministratorMayAccessUserData() {
        UUID user = UUID.randomUUID();
        StepVerifier
            .create(new UserAuthorization(() -> Mono.just(new CurrentActor.Actor(user, false))).requireOwner(user))
            .verifyComplete();
        StepVerifier.create(new UserAuthorization(() -> Mono.just(new CurrentActor.Actor(UUID.randomUUID(), true)))
            .requireOwner(user)).verifyComplete();
    }

    @Test
    void anotherUserOrMissingIdentityCannotAccessUserData() {
        UUID user = UUID.randomUUID();
        StepVerifier
            .create(new UserAuthorization(() -> Mono.just(new CurrentActor.Actor(UUID.randomUUID(), false)))
                .requireOwner(user))
            .verifyError(UserAccessDeniedException.class);
        StepVerifier.create(new UserAuthorization(Mono::empty).requireOwner(user))
            .verifyError(UserAccessDeniedException.class);
    }
}
