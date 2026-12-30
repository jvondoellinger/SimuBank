package com.jvond.simubank.apis.users.application.features.changeuserpassword;
import com.jvond.simubank.apis.users.domain.aggregates.*;
import com.jvond.simubank.apis.users.domain.valueobjects.*;
import com.jvond.simubank.apis.users.domain.exceptions.*;
import com.jvond.simubank.apis.users.domain.ports.UserRepository;
import com.jvond.simubank.shared.passwords.PasswordHasher;
import com.jvond.simubank.shared.exceptions.PasswordHashingException;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import java.util.UUID;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class ChangeUserPasswordHandlerTest {
    @Test
    void verifiesCurrentPasswordBeforeHashingAndSavingReplacement() {
        var users = mock(UserRepository.class);
        var hashes = mock(PasswordHasher.class);
        var user = user();
        when(users.findById(user.getId())).thenReturn(Mono.just(user));
        when(hashes.matches(any(), eq("old-test-hash"))).thenReturn(Mono.just(true));
        when(hashes.hash(any())).thenReturn(Mono.just("new-test-hash"));
        when(users.save(any())).thenAnswer(call -> Mono.just(call.getArgument(0)));
        StepVerifier.create(new ChangeUserPasswordHandler(users, hashes).handle(command(user)))
            .assertNext(saved -> {
                assertEquals("new-test-hash", saved.getPasswordHash().orElseThrow().value());
                assertEquals(UserStatus.PENDING, saved.getStatus());
            })
            .verifyComplete();
        var order = inOrder(hashes, users);
        order.verify(users).findById(user.getId());
        order.verify(hashes).matches(any(), eq("old-test-hash"));
        order.verify(hashes).hash(any());
        order.verify(users).save(user);
    }

    @Test
    void wrongCurrentPasswordNeverHashesOrPersists() {
        var users = mock(UserRepository.class);
        var hashes = mock(PasswordHasher.class);
        var user = user();
        var original = user.snapshot();
        when(users.findById(user.getId())).thenReturn(Mono.just(user));
        when(hashes.matches(any(), any())).thenReturn(Mono.just(false));
        StepVerifier.create(new ChangeUserPasswordHandler(users, hashes).handle(command(user)))
            .expectError(InvalidCurrentPasswordException.class)
            .verify();
        verify(hashes, never()).hash(any());
        verify(users, never()).save(any());
        assertEquals(original, user.snapshot());
    }

    @Test
    void restrictedAndLegacyUsersAreRejectedBeforeCryptography() {
        var users = mock(UserRepository.class);
        var hashes = mock(PasswordHasher.class);
        var user = user();
        user.block();
        when(users.findById(user.getId())).thenReturn(Mono.just(user));
        StepVerifier.create(new ChangeUserPasswordHandler(users, hashes).handle(command(user)))
            .expectError(InvalidUserStateException.class)
            .verify();
        var legacy = User.register(UUID.randomUUID(), new Email("legacy@example.invalid"), "Legacy");
        when(users.findById(legacy.getId())).thenReturn(Mono.just(legacy));
        StepVerifier.create(new ChangeUserPasswordHandler(users, hashes).handle(command(legacy)))
            .expectError(InvalidUserStateException.class)
            .verify();
        verifyNoInteractions(hashes);
        verify(users, never()).save(any());
    }

    @Test
    void missingUserCompletesNormallyWithoutHashing() {
        var users = mock(UserRepository.class);
        var hashes = mock(PasswordHasher.class);
        when(users.findById(any())).thenReturn(Mono.empty());
        StepVerifier.create(new ChangeUserPasswordHandler(users, hashes).handle(command(user()))).verifyComplete();
        verifyNoInteractions(hashes);
    }

    @Test
    void samePasswordAndTechnicalFailuresNeverPersistReplacement() {
        var users = mock(UserRepository.class);
        var hashes = mock(PasswordHasher.class);
        var user = user();
        when(users.findById(user.getId())).thenReturn(Mono.just(user));
        when(hashes.matches(any(), any())).thenReturn(Mono.just(true));
        StepVerifier
            .create(new ChangeUserPasswordHandler(users, hashes).handle(
                new ChangeUserPasswordCommand(user.getId(), "Same valid password!", "Same valid password!")))
            .expectError(InvalidUserDataException.class)
            .verify();
        verify(hashes, never()).hash(any());
        when(hashes.hash(any())).thenReturn(Mono.error(new PasswordHashingException()));
        StepVerifier.create(new ChangeUserPasswordHandler(users, hashes).handle(command(user)))
            .expectError(PasswordHashingException.class)
            .verify();
        verify(users, never()).save(any());
        assertEquals("old-test-hash", user.getPasswordHash().orElseThrow().value());
    }

    @Test
    void requestAndCommandDoNotExposeRawPasswordsInStringOutput() {
        assertEquals("ChangeUserPasswordRequest[redacted]",
            new ChangeUserPasswordRequest(java.util.UUID.randomUUID(), "private-current", "private-new")
                .toString());
        assertEquals("ChangeUserPasswordCommand[redacted]",
            new ChangeUserPasswordCommand(UUID.randomUUID(), "private-current", "private-new").toString());
    }

    private User user() {
        var user = User.register(UUID.randomUUID(), new Email("user@example.invalid"), "User");
        user.createPassword(new PasswordHash("old-test-hash"));
        return user;
    }

    private ChangeUserPasswordCommand command(User user) {
        return new ChangeUserPasswordCommand(user.getId(), "Current password 123!", "Replacement password 456!");
    }
}
