package com.jvond.simubank.apis.users.application.features.createuser;
import com.jvond.simubank.apis.users.domain.aggregates.*;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.apis.users.domain.exceptions.*;
import com.jvond.simubank.shared.passwords.PasswordHasher;
import com.jvond.simubank.shared.exceptions.PasswordHashingException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import java.util.concurrent.atomic.AtomicReference;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class CreateUserHandlerTest {
    @Test
    void hashesBeforeSavingAndClearsTemporaryPasswordBuffers() {
        var users = mock(UserRepository.class);
        var hashes = mock(PasswordHasher.class);
        var buffer = new AtomicReference<char[]>();
        when(users.existsByEmail(any())).thenReturn(Mono.just(false));
        when(hashes.hash(any(char[].class))).thenAnswer(call -> {
            buffer.set(call.getArgument(0));
            return Mono.just("encoded-test-hash");
        });
        when(users.save(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));
        var command = new CreateUserCommand("user@example.invalid", "User", "Valid test password 123!");
        StepVerifier.create(new CreateUserHandler(users, hashes).handle(command)).assertNext(user -> {
            assertEquals(UserStatus.PENDING, user.getStatus());
            assertEquals("encoded-test-hash", user.getPasswordHash().orElseThrow().value());
            assertTrue(user.getPasswordUpdatedAt().isPresent());
        }).verifyComplete();
        assertEquals(0, new String(buffer.get()).chars().filter(c -> c != 0).count());
        var saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertFalse(saved.getValue().snapshot().toString().contains("encoded-test-hash"));
    }

    @Test
    void duplicateAndHashFailureNeverWriteUsers() {
        var users = mock(UserRepository.class);
        var hashes = mock(PasswordHasher.class);
        var command = new CreateUserCommand("user@example.invalid", "User", "Valid test password 123!");
        when(users.existsByEmail(any())).thenReturn(Mono.just(true));
        StepVerifier.create(new CreateUserHandler(users, hashes).handle(command))
            .expectError(UserEmailAlreadyInUseException.class)
            .verify();
        verifyNoInteractions(hashes);
        verify(users, never()).save(any());
        when(users.existsByEmail(any())).thenReturn(Mono.just(false));
        when(hashes.hash(any())).thenReturn(Mono.error(new PasswordHashingException()));
        StepVerifier.create(new CreateUserHandler(users, hashes).handle(command))
            .expectError(PasswordHashingException.class)
            .verify();
        verify(users, never()).save(any());
    }

    @Test
    void invalidPasswordFailsBeforeQueriesAndSensitiveRepresentationsAreRedacted() {
        var users = mock(UserRepository.class);
        var hashes = mock(PasswordHasher.class);
        StepVerifier
            .create(new CreateUserHandler(users, hashes)
                .handle(new CreateUserCommand("user@example.invalid", "User", "short")))
            .expectError(InvalidUserDataException.class)
            .verify();
        verifyNoInteractions(users, hashes);
        assertEquals("CreateUserCommand[redacted]",
            new CreateUserCommand("user@example.invalid", "User", "Private password").toString());
        assertEquals("CreateUserRequest[redacted]",
            new CreateUserRequest("user@example.invalid", "User", "Private password").toString());
    }
}
