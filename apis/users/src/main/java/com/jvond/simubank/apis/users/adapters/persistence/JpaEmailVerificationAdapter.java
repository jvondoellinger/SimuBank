package com.jvond.simubank.apis.users.adapters.persistence;

import com.jvond.simubank.apis.users.adapters.persistence.jpa.*;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.entities.EmailVerification;
import com.jvond.simubank.apis.users.domain.ports.EmailVerificationRepository;
import com.jvond.simubank.shared.exceptions.RepositoryReadException;
import com.jvond.simubank.shared.exceptions.RepositoryWriteException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;
import reactor.core.scheduler.Scheduler;
import java.util.UUID;
import java.util.function.Supplier;

@Repository
public class JpaEmailVerificationAdapter implements EmailVerificationRepository {
    private static final Logger LOG = LoggerFactory.getLogger(JpaEmailVerificationAdapter.class);
    private final JpaEmailVerificationRepository repository;
    private final UserVerificationJpaTransactions transactions;
    private final Scheduler scheduler;
    public JpaEmailVerificationAdapter(JpaEmailVerificationRepository repository, UserVerificationJpaTransactions transactions,
                                      @Qualifier("usersPersistenceScheduler") Scheduler scheduler) {
        this.repository = repository; this.transactions = transactions; this.scheduler = scheduler;
    }
    public Mono<EmailVerification> findByUserId(UUID id) {
        return execute(Operation.READ, () -> repository.findById(id).map(EmailVerificationJpaMapper::toDomain).orElse(null));
    }
    public Mono<EmailVerification> save(User user, EmailVerification verification) {
        return execute(Operation.SAVE, () -> transactions.save(user, verification));
    }
    public Mono<User> complete(User user, EmailVerification verification) {
        return execute(Operation.COMPLETE, () -> transactions.complete(user, verification));
    }
    private <T> Mono<T> execute(Operation operation, Supplier<T> action) {
        return Mono.defer(() -> {
            UUID attempt = UUID.randomUUID();
            LOG.info("User verification operation={} operationId={} outcome=started", operation, attempt);
            return Mono.fromCallable(action::get).subscribeOn(scheduler)
                    .doOnSuccess(value -> LOG.info("User verification operation={} operationId={} outcome={}",
                            operation, attempt, value == null ? "not_found" : "completed"))
                    .onErrorMap(error -> {
                        LOG.error("User verification operation={} operationId={} outcome=failed errorType={}",
                                operation, attempt, error.getClass().getName());
                        return operation == Operation.READ ? new RepositoryReadException("Could not read verification.", error)
                                : new RepositoryWriteException("Could not persist verification.", error);
                    }).doFinally(signal -> {
                        if (signal == SignalType.CANCEL) {
                            LOG.warn("User verification operation={} operationId={} outcome=cancelled detail=In-flight_JDBC_may_still_complete", operation, attempt);
                        }
                    });
        });
    }
    private enum Operation { READ, SAVE, COMPLETE }
}
