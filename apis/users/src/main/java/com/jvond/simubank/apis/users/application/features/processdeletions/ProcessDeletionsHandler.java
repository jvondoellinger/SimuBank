package com.jvond.simubank.apis.users.application.features.processdeletions;
import com.jvond.simubank.apis.users.domain.ports.UserDeletionRepository;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.shared.commands.*;
import com.jvond.simubank.shared.events.*;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.reactive.TransactionalOperator;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;
@Component
public final class ProcessDeletionsHandler implements CommandHandler<ProcessDeletionsResult> {
    private static final Logger LOG = LoggerFactory.getLogger(ProcessDeletionsHandler.class);
    private final UserDeletionRepository deletions;
    private final DomainEvents events;
    private final TransactionalOperator transactions;
    private final com.jvond.simubank.shared.identity.UserLifecycleLock lifecycle;
    public ProcessDeletionsHandler(UserDeletionRepository deletions, DomainEvents events, TransactionalOperator transactions, com.jvond.simubank.shared.identity.UserLifecycleLock lifecycle) {
        this.deletions = deletions;
        this.events = events;
        this.transactions = transactions;
        this.lifecycle = lifecycle;
    }
    @Bean static EventType userDeletedEventType() { return new EventType("user.deleted.v1", UserDeleted.class); }
    public Mono<ProcessDeletionsResult> handle(Command<ProcessDeletionsResult> input) {
        return Mono.defer(() -> {
            int limit = ((ProcessDeletionsCommand) input).batchSize();
            if (limit < 1 || limit > 500) { return Mono.error(new InvalidUserDataException("Batch size must be between 1 and 500.")); }
            return deletions.findDueForDeletion(limit).concatMap(user -> transactions.transactional(lifecycle.acquire(user.getId()).then(deletions.deleteIfDue(user))
                            .flatMap(deleted -> deleted ? events.publish(new UserDeleted(UUID.randomUUID(), Instant.now(), user.getId())).thenReturn(true) : Mono.just(false)))
                            .map(deleted -> deleted ? Outcome.DELETED : Outcome.SKIPPED)
                            .onErrorResume(error -> {
                                LOG.error("User deletion batch item outcome=failed errorType={}", error.getClass().getName());
                                return Mono.just(Outcome.FAILED);
                            })).collectList().map(items -> new ProcessDeletionsResult(items.size(),
                            (int) items.stream().filter(item -> item == Outcome.DELETED).count(),
                            (int) items.stream().filter(item -> item == Outcome.SKIPPED).count(),
                            (int) items.stream().filter(item -> item == Outcome.FAILED).count(), items.size() == limit));
        });
    }
    private enum Outcome { DELETED, SKIPPED, FAILED }
}
