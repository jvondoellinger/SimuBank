package com.jvond.simubank.apis.users.domain.aggregates;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserStateException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * <p><strong>en-US:</strong> User identity and lifecycle, separate from customer and banking data.</p>
 *
 * <p><strong>pt-BR:</strong> Identidade e ciclo de vida do usuário, separados dos dados de cliente e
 *     bancários.</p>
 */
public final class User {

    public static final Duration DELETION_DELAY = Duration.ofDays(90);

    private final UUID id;
    private final Clock clock;
    private final Instant createdAt;
    private final Long version;
    private Email email;
    private String displayName;
    private UserStatus status;
    private Instant updatedAt;
    private Instant deactivatedAt;
    private Instant deletionRequestedAt;
    private Instant deletionScheduledAt;
    private UserStatus statusBeforeBlocking;
    private UserStatus statusBeforeDeletion;

    private User(UUID id, Email email, String displayName, Clock clock) {
        if (id == null || email == null || clock == null) {
            throw new InvalidUserDataException("User ID, email, and clock are required.");
        }
        Instant now = clock.instant();
        this.id = id;
        this.clock = clock;
        this.email = email;
        this.displayName = validateDisplayName(displayName);
        this.createdAt = now;
        this.version = null;
        this.updatedAt = now;
        this.status = UserStatus.PENDING;
    }

    public static User register(UUID id, Email email, String displayName) {
        return new User(id, email, displayName, Clock.systemUTC());
    }

    private User(UserState state, Clock clock) {
        this.id = state.id();
        this.clock = clock;
        this.createdAt = state.createdAt();
        this.version = state.version();
        this.email = state.email();
        this.displayName = state.displayName();
        this.status = state.status();
        this.updatedAt = state.updatedAt();
        this.deactivatedAt = state.deactivatedAt();
        this.deletionRequestedAt = state.deletionRequestedAt();
        this.deletionScheduledAt = state.deletionScheduledAt();
        this.statusBeforeBlocking = state.statusBeforeBlocking();
        this.statusBeforeDeletion = state.statusBeforeDeletion();
    }

    /**
     * <p><strong>en-US:</strong> Restores validated state without replaying lifecycle operations.</p>
     * <p><strong>pt-BR:</strong> Restaura estado validado sem repetir operações do ciclo de vida.</p>
     *
     * @param state en-US: validated snapshot; pt-BR: snapshot validado
     * @return en-US: restored aggregate; pt-BR: agregado restaurado
     */
    public static User restore(UserState state) {
        if (state == null) {
            throw new InvalidUserDataException("User state is required.");
        }
        return new User(state, Clock.systemUTC());
    }

    public UserState snapshot() {
        return new UserState(id, email, displayName, status, createdAt, updatedAt, deactivatedAt,
                deletionRequestedAt, deletionScheduledAt, statusBeforeBlocking, statusBeforeDeletion, version);
    }

    // Package-private clock selection keeps time-boundary tests deterministic.
    static User register(UUID id, Email email, String displayName, Clock clock) {
        return new User(id, email, displayName, clock);
    }

    public void updateProfile(Email email, String displayName) {
        requireStatus(UserOperation.UPDATE_PROFILE);
        Instant now = currentChangeTime();
        if (email == null) {
            throw new InvalidUserDataException("Email is required.");
        }
        String validatedName = validateDisplayName(displayName);
        if (!this.email.equals(email)) {
            this.status = UserStatus.PENDING;
        }
        this.email = email;
        this.displayName = validatedName;
        this.updatedAt = now;
    }

    public void activate() {
        requireStatus(UserOperation.ACTIVATE);
        Instant now = currentChangeTime();
        status = UserStatus.ACTIVE;
        updatedAt = now;
    }

    public void block() {
        requireStatus(UserOperation.BLOCK);
        Instant now = currentChangeTime();
        statusBeforeBlocking = status;
        status = UserStatus.BLOCKED;
        updatedAt = now;
    }

    /**
     * <p><strong>en-US:</strong> Restores the previous status without implicitly activating a pending
     *     user.</p>
     *
     * <p><strong>pt-BR:</strong> Restaura o status anterior sem ativar implicitamente um usuário
     *     pendente.</p>
     */
    public void unblock() {
        requireStatus(UserOperation.UNBLOCK);
        Instant now = currentChangeTime();
        status = statusBeforeBlocking;
        statusBeforeBlocking = null;
        updatedAt = now;
    }

    public void deactivate() {
        requireStatus(UserOperation.DEACTIVATE);
        Instant now = currentChangeTime();
        status = UserStatus.INACTIVE;
        deactivatedAt = now;
        updatedAt = now;
    }

    /**
     * <p><strong>en-US:</strong> Disables access immediately and schedules eligibility exactly 90 days
     *     later.</p>
     *
     * <p><strong>pt-BR:</strong> Desabilita o acesso imediatamente e agenda a elegibilidade para exclusão
     *     exatamente 90 dias depois.</p>
     */
    public void scheduleDeletion() {
        requireStatus(UserOperation.SCHEDULE_DELETION);
        Instant now = currentChangeTime();
        Instant scheduledAt = now.plus(DELETION_DELAY);
        statusBeforeDeletion = status;
        status = UserStatus.DELETION_SCHEDULED;
        deletionRequestedAt = now;
        deletionScheduledAt = scheduledAt;
        updatedAt = now;
    }

    /**
     * <p><strong>en-US:</strong> Restores the exact previous status, including an existing block.</p>
     *
     * <p><strong>pt-BR:</strong> Restaura o status exato anterior, incluindo um bloqueio existente.</p>
     */
    public void cancelDeletion() {
        requireStatus(UserOperation.CANCEL_DELETION);
        Instant now = currentChangeTime();
        status = statusBeforeDeletion;
        statusBeforeDeletion = null;
        deletionRequestedAt = null;
        deletionScheduledAt = null;
        updatedAt = now;
    }

    public boolean canAccess() {
        return status == UserStatus.ACTIVE;
    }

    public boolean isDeletionDue() {
        Instant now = clock.instant();
        return status == UserStatus.DELETION_SCHEDULED && !now.isBefore(deletionScheduledAt);
    }

    private void requireStatus(UserOperation operation) {
        if (!operation.isAllowedFor(status)) {
            throw new InvalidUserStateException("Cannot perform " + operation + " for a user with status " + status + ".");
        }
    }

    private Instant currentChangeTime() {
        Instant now = clock.instant();
        if (now.isBefore(updatedAt)) {
            throw new InvalidUserDataException("Change time must not precede the last update.");
        }
        return now;
    }

    private static String validateDisplayName(String value) {
        if (value == null || value.isBlank() || value.strip().length() > 100) {
            throw new InvalidUserDataException("Display name must contain between 1 and 100 characters.");
        }
        return value.strip();
    }

    public UUID getId() { return id; }
    public Email getEmail() { return email; }
    public String getDisplayName() { return displayName; }
    public UserStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Optional<Instant> getDeactivatedAt() { return Optional.ofNullable(deactivatedAt); }
    public Optional<Instant> getDeletionRequestedAt() { return Optional.ofNullable(deletionRequestedAt); }
    public Optional<Instant> getDeletionScheduledAt() { return Optional.ofNullable(deletionScheduledAt); }
}
