package com.jvond.simubank.apis.users.domain.aggregates;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserStateException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** User identity and lifecycle, separate from customer and banking data. */
public final class User {

    public static final Duration DELETION_DELAY = Duration.ofDays(90);

    private final UUID id;
    private final Instant createdAt;
    private Email email;
    private String displayName;
    private UserStatus status;
    private Instant updatedAt;
    private Instant deactivatedAt;
    private Instant deletionRequestedAt;
    private Instant deletionScheduledAt;
    private UserStatus statusBeforeBlocking;
    private UserStatus statusBeforeDeletion;

    private User(UUID id, Email email, String displayName, Instant now) {
        if (id == null || email == null || now == null) {
            throw new InvalidUserDataException("User ID, email, and creation time are required.");
        }
        this.id = id;
        this.email = email;
        this.displayName = validateDisplayName(displayName);
        this.createdAt = now;
        this.updatedAt = now;
        this.status = UserStatus.PENDING;
    }

    public static User register(UUID id, Email email, String displayName, Instant now) {
        return new User(id, email, displayName, now);
    }

    public void updateProfile(Email email, String displayName, Instant now) {
        requireStatus("update the profile", UserStatus.PENDING, UserStatus.ACTIVE);
        validateChangeTime(now);
        if (email == null) {
            throw new InvalidUserDataException("Email is required.");
        }
        String validatedName = validateDisplayName(displayName);
        this.email = email;
        this.displayName = validatedName;
        this.updatedAt = now;
    }

    public void activate(Instant now) {
        requireStatus("activate", UserStatus.PENDING, UserStatus.INACTIVE);
        validateChangeTime(now);
        status = UserStatus.ACTIVE;
        updatedAt = now;
    }

    public void block(Instant now) {
        requireStatus("block", UserStatus.PENDING, UserStatus.ACTIVE);
        validateChangeTime(now);
        statusBeforeBlocking = status;
        status = UserStatus.BLOCKED;
        updatedAt = now;
    }

    /** Restores the previous status without implicitly activating a pending user. */
    public void unblock(Instant now) {
        requireStatus("unblock", UserStatus.BLOCKED);
        validateChangeTime(now);
        status = statusBeforeBlocking;
        statusBeforeBlocking = null;
        updatedAt = now;
    }

    public void deactivate(Instant now) {
        requireStatus("deactivate", UserStatus.PENDING, UserStatus.ACTIVE);
        validateChangeTime(now);
        status = UserStatus.INACTIVE;
        deactivatedAt = now;
        updatedAt = now;
    }

    /** Disables access immediately and schedules eligibility exactly 90 days later. */
    public void scheduleDeletion(Instant now) {
        if (status == UserStatus.DELETION_SCHEDULED) {
            throw new InvalidUserStateException("User deletion is already scheduled.");
        }
        validateChangeTime(now);
        Instant scheduledAt = now.plus(DELETION_DELAY);
        statusBeforeDeletion = status;
        status = UserStatus.DELETION_SCHEDULED;
        deletionRequestedAt = now;
        deletionScheduledAt = scheduledAt;
        updatedAt = now;
    }

    /** Restores the exact previous status, including an existing block. */
    public void cancelDeletion(Instant now) {
        requireStatus("cancel deletion", UserStatus.DELETION_SCHEDULED);
        validateChangeTime(now);
        status = statusBeforeDeletion;
        statusBeforeDeletion = null;
        deletionRequestedAt = null;
        deletionScheduledAt = null;
        updatedAt = now;
    }

    public boolean canAccess() {
        return status == UserStatus.ACTIVE;
    }

    public boolean isDeletionDue(Instant now) {
        if (now == null) {
            throw new InvalidUserDataException("Evaluation time is required.");
        }
        return status == UserStatus.DELETION_SCHEDULED && !now.isBefore(deletionScheduledAt);
    }

    private void requireStatus(String operation, UserStatus... allowedStatuses) {
        for (UserStatus allowed : allowedStatuses) {
            if (status == allowed) {
                return;
            }
        }
        throw new InvalidUserStateException("Cannot " + operation + " a user with status " + status + ".");
    }

    private void validateChangeTime(Instant now) {
        if (now == null || now.isBefore(updatedAt)) {
            throw new InvalidUserDataException("Change time must not precede the last update.");
        }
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
