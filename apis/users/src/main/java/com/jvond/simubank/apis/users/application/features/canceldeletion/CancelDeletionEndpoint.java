package com.jvond.simubank.apis.users.application.features.canceldeletion;

import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.entities.PasswordRecovery;
import com.jvond.simubank.apis.users.domain.exceptions.VerificationException;
import com.jvond.simubank.apis.users.domain.ports.*;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.exceptions.EmailDeliveryException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.time.Instant;

import static com.jvond.simubank.apis.users.domain.exceptions.VerificationException.Reason.*;

@RestController
public final class CancelDeletionEndpoint {
    private final DeletionCancellationRepository cancellations;
    private final VerificationCodes codes;
    private final UserEmailSender mail;

    public CancelDeletionEndpoint(DeletionCancellationRepository cancellations, VerificationCodes codes, UserEmailSender mail) {
        this.cancellations = cancellations;
        this.codes = codes;
        this.mail = mail;
    }

    @PostMapping("/api/users/deletion/cancellation")
    public Mono<ResponseEntity<Void>> request(@RequestBody CancellationRequest request) {
        return Mono.defer(() -> cancellations.withLockedAccount(new Email(request.email()), (user, existing) -> {
            if (user.getStatus() != UserStatus.DELETION_SCHEDULED ||
                    !Instant.now().isBefore(user.snapshot().deletionScheduledAt())) return Mono.empty();
            String code = codes.generate();
            String digest = codes.deletionCancellationDigest(user.getId(), user.getEmail(), code);
            PasswordRecovery challenge;
            try {
                challenge = existing.orElseGet(() -> PasswordRecovery.issue(user, digest));
                if (existing.isPresent()) challenge.replace(user, digest);
            } catch (VerificationException limited) {
                if (limited.getReason() == RATE_LIMITED) return Mono.empty();
                return Mono.error(limited);
            }
            return cancellations.save(challenge).thenReturn(new Delivery(user.getEmail(), code));
        })).flatMap(delivery -> mail.sendDeletionCancellation(delivery.email(), delivery.code())
                .onErrorResume(EmailDeliveryException.class, error -> Mono.empty()))
                .thenReturn(ResponseEntity.accepted().cacheControl(CacheControl.noStore()).build());
    }

    @PostMapping("/api/users/deletion/cancellation/confirm")
    public Mono<ResponseEntity<Void>> confirm(@RequestBody CancellationConfirmation request) {
        if (request.code() == null || !request.code().matches("[0-9]{8}"))
            return Mono.error(new VerificationException(INVALID_CODE));
        return Mono.defer(() -> cancellations.withLockedAccount(new Email(request.email()), (user, existing) -> {
            if (user.getStatus() != UserStatus.DELETION_SCHEDULED || existing.isEmpty() ||
                    !Instant.now().isBefore(user.snapshot().deletionScheduledAt())) return Mono.just(new Result(INVALID_CODE));
            PasswordRecovery challenge = existing.orElseThrow();
            boolean accepted;
            try {
                accepted = challenge.verify(user, codes.deletionCancellationDigest(user.getId(), user.getEmail(), request.code()));
            } catch (VerificationException invalid) {
                return Mono.just(new Result(invalid.getReason()));
            }
            if (!accepted) return cancellations.save(challenge).thenReturn(new Result(INVALID_CODE));
            user.cancelDeletion();
            return cancellations.complete(user, challenge).thenReturn(new Result(null));
        })).defaultIfEmpty(new Result(INVALID_CODE)).flatMap(result -> {
            if (result.reason() != null) return Mono.error(new VerificationException(result.reason()));
            return Mono.just(ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build());
        });
    }

    public record CancellationRequest(String email) {}
    public record CancellationConfirmation(String email, String code) {
        @Override public String toString() { return "CancellationConfirmation[redacted]"; }
    }
    private record Delivery(Email email, String code) {
        @Override public String toString() { return "Delivery[redacted]"; }
    }
    private record Result(VerificationException.Reason reason) {}
}
