package com.jvond.simubank.apis.users.application.features.processdeletions;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.ports.UserDeletionRepository;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.*;
import reactor.test.StepVerifier;
import java.util.UUID;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class ProcessDeletionsHandlerTest {
    @Test
    void reportsPartialFailuresWithoutStoppingOtherCandidates() {
        var port = mock(UserDeletionRepository.class);
        var a = user();
        var b = user();
        var c = user();
        when(port.findDueForDeletion(3)).thenReturn(Flux.just(a, b, c));
        when(port.deleteIfDue(a)).thenReturn(Mono.just(true));
        when(port.deleteIfDue(b)).thenReturn(Mono.error(new RuntimeException("database unavailable")));
        when(port.deleteIfDue(c)).thenReturn(Mono.just(false));
        var users = mock(com.jvond.simubank.apis.users.domain.ports.UserRepository.class);
        for (User user : java.util.List.of(a, b, c))
            when(users.findById(user.getId())).thenReturn(Mono.just(user));
        var jobs = mock(com.jvond.simubank.shared.jobs.JobQueue.class);
        when(jobs.drain(any(), anyInt(), any(), any())).thenAnswer(invocation -> {
            java.util.function.IntFunction<Flux<UUID>> source = invocation.getArgument(2);
            java.util.function.Function<UUID, Mono<Boolean>> handler = invocation.getArgument(3);
            return source.apply(3)
                .concatMap(id -> handler.apply(id).map(value -> value ? 1 : 0).onErrorReturn(-1))
                .collectList()
                .map(results -> new com.jvond.simubank.shared.jobs.JobQueue.DrainResult(3,
                    (int) results.stream().filter(value -> value == 1).count(),
                    (int) results.stream().filter(value -> value == 0).count(),
                    (int) results.stream().filter(value -> value == -1).count(), true));
        });
        var events = mock(com.jvond.simubank.shared.events.DomainEvents.class);
        when(events.publish(any())).thenReturn(Mono.empty());
        var transactions = mock(org.springframework.transaction.reactive.TransactionalOperator.class);
        when(transactions.transactional(org.mockito.ArgumentMatchers.<Mono<Boolean>>any()))
            .thenAnswer(invocation -> invocation.getArgument(0));
        var lifecycle = mock(com.jvond.simubank.shared.identity.UserLifecycleLock.class);
        when(lifecycle.acquire(any())).thenReturn(Mono.empty());
        StepVerifier.create(new ProcessDeletionsHandler(port, users, events, transactions, lifecycle, jobs)
            .handle(new ProcessDeletionsCommand(3))).assertNext(result -> {
                assertEquals(3, result.scanned());
                assertEquals(1, result.deleted());
                assertEquals(1, result.failed());
                assertEquals(1, result.skipped());
                assertTrue(result.batchLimitReached());
            }).verifyComplete();
    }

    private User user() {
        return User.register(UUID.randomUUID(), new Email("user@example.com"), "User");
    }
}
