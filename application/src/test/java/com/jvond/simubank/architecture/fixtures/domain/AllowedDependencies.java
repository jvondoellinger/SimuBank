package com.jvond.simubank.architecture.fixtures.domain;

import com.jvond.simubank.shared.repositories.BaseRepository;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public class AllowedDependencies {
    private Optional<Instant> timestamp;
    private Mono<String> result;
    private Flux<UUID> identifiers;
    private Publisher<String> publisher;
    private BaseRepository<LocalEntity, UUID> repository;

    private static final class LocalEntity {
    }
}
