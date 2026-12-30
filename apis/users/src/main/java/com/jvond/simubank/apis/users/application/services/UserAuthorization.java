package com.jvond.simubank.apis.users.application.services;

import com.jvond.simubank.apis.users.domain.exceptions.UserAccessDeniedException;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.UUID;

@Component
public final class UserAuthorization {
    private final CurrentActor actor;

    public UserAuthorization(CurrentActor actor) {
        this.actor = actor;
    }

    public Mono<Void> requireOwner(UUID userId) {
        return actor.current()
            .filter(caller -> caller.administrator() || caller.userId().equals(userId))
            .switchIfEmpty(Mono.error(new UserAccessDeniedException()))
            .then();
    }
}
