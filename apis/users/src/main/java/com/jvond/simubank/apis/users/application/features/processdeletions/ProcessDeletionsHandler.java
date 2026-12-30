package com.jvond.simubank.apis.users.application.features.processdeletions;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserDeletionRepository;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.shared.commands.*;
import com.jvond.simubank.shared.events.*;
import com.jvond.simubank.shared.identity.UserLifecycleLock;
import com.jvond.simubank.shared.jobs.JobQueue;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.time.Instant;
import java.util.UUID;

@Component
public final class ProcessDeletionsHandler implements CommandHandler<ProcessDeletionsResult> {
    private final UserDeletionRepository deletions;
    private final UserRepository users;
    private final DomainEvents events;
    private final TransactionalOperator transactions;
    private final UserLifecycleLock lifecycle;
    private final JobQueue jobs;

    public ProcessDeletionsHandler(
        UserDeletionRepository deletions,
        UserRepository users,
        DomainEvents events,
        TransactionalOperator transactions,
        UserLifecycleLock lifecycle,
        JobQueue jobs) {
        this.deletions = deletions;
        this.users = users;
        this.events = events;
        this.transactions = transactions;
        this.lifecycle = lifecycle;
        this.jobs = jobs;
    }

    @Bean
    static EventType userDeletedEventType() {
        return new EventType("user.deleted.v1", UserDeleted.class);
    }

    @Override
    public Mono<ProcessDeletionsResult> handle(Command<ProcessDeletionsResult> input) {
        return Mono.defer(() -> {
            int limit = ((ProcessDeletionsCommand) input).batchSize();
            if (limit < 1 || limit > 500)
                return Mono.error(new InvalidUserDataException("Batch size must be between 1 and 500."));
            return jobs
                .drain(JobQueue.Kind.USER_DELETION, limit,
                    size -> deletions.findDueForDeletion(size).map(User::getId), this::delete)
                .map(result -> new ProcessDeletionsResult(result.scanned(), result.completed(), result.skipped(),
                    result.failed(), result.morePending()));
        });
    }

    private Mono<Boolean> delete(UUID userId) {
        return transactions.transactional(lifecycle.acquire(userId)
            .then(users.findById(userId))
            .flatMap(deletions::deleteIfDue)
            .flatMap(deleted -> deleted
                ? events.publish(new UserDeleted(UUID.randomUUID(), Instant.now(), userId)).thenReturn(true)
                : Mono.just(false))
            .defaultIfEmpty(false));
    }
}
