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
    @Test void reportsPartialFailuresWithoutStoppingOtherCandidates() {
        var port=mock(UserDeletionRepository.class);
        var a=user();var b=user();var c=user();
        when(port.findDueForDeletion(3)).thenReturn(Flux.just(a,b,c));
        when(port.deleteIfDue(a)).thenReturn(Mono.just(true));
        when(port.deleteIfDue(b)).thenReturn(Mono.error(new RuntimeException("database unavailable")));
        when(port.deleteIfDue(c)).thenReturn(Mono.just(false));
        var events = mock(com.jvond.simubank.shared.events.DomainEvents.class);
        when(events.publish(any())).thenReturn(Mono.empty());
        var transactions = mock(org.springframework.transaction.reactive.TransactionalOperator.class);
        when(transactions.transactional(org.mockito.ArgumentMatchers.<Mono<Boolean>>any())).thenAnswer(invocation -> invocation.getArgument(0));
        var lifecycle = mock(com.jvond.simubank.shared.identity.UserLifecycleLock.class);
        when(lifecycle.acquire(any())).thenReturn(Mono.empty());
        StepVerifier.create(new ProcessDeletionsHandler(port, events, transactions, lifecycle).handle(new ProcessDeletionsCommand(3)))
            .assertNext(result -> { assertEquals(3,result.scanned()); assertEquals(1,result.deleted());
                assertEquals(1,result.failed());assertEquals(1,result.skipped());assertTrue(result.batchLimitReached()); })
            .verifyComplete();
    }
    private User user() { return User.register(UUID.randomUUID(),new Email("user@example.com"),"User"); }
}
