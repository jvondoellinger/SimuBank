package com.jvond.simubank.apis.users.application.features.processdeletions;
import com.jvond.simubank.apis.users.domain.ports.UserDeletionRepository;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.shared.commands.*;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;
@Component
public final class ProcessDeletionsHandler implements CommandHandler<ProcessDeletionsResult> {
    private static final Logger LOG = LoggerFactory.getLogger(ProcessDeletionsHandler.class);
    private final UserDeletionRepository deletions;
    public ProcessDeletionsHandler(UserDeletionRepository deletions) { this.deletions = deletions; }
    public Mono<ProcessDeletionsResult> handle(Command<ProcessDeletionsResult> input) {
        return Mono.defer(() -> {
            int limit = ((ProcessDeletionsCommand) input).batchSize();
            if (limit < 1 || limit > 500) { return Mono.error(new InvalidUserDataException("Batch size must be between 1 and 500.")); }
            return deletions.findDueForDeletion(limit).concatMap(user -> deletions.deleteIfDue(user)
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
