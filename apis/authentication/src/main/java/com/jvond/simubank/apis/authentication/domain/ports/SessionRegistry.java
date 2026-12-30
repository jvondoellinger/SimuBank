package com.jvond.simubank.apis.authentication.domain.ports;
import com.jvond.simubank.apis.authentication.domain.valueobjects.*;
import reactor.core.publisher.Mono;
import java.util.UUID;
import java.util.List;

public interface SessionRegistry {
    Mono<Session> open(Session candidate);

    Mono<Session> rotate(AuthenticationToken previous, Session replacement);

    Mono<Void> validate(AuthenticationToken token);

    Mono<Void> revoke(UUID userId, UUID sessionId);

    Mono<Void> erase(UUID userId);

    Mono<List<Session>> list(UUID userId);
}
