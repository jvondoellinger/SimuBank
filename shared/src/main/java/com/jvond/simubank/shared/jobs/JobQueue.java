package com.jvond.simubank.shared.jobs;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntFunction;

/** On-demand durable delivery of eligible job references. A handler returns false for stale work. */
public interface JobQueue {
    enum Kind {
        USER_DELETION, SCHEDULED_PAYMENT
    }

    record DrainResult(int scanned, int completed, int skipped, int failed, boolean morePending) {
    }

    Mono<DrainResult> drain(
        Kind kind,
        int limit,
        IntFunction<Flux<UUID>> eligible,
        Function<UUID, Mono<Boolean>> handler);
}
