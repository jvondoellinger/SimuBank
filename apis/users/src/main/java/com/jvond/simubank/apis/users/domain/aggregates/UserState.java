package com.jvond.simubank.apis.users.domain.aggregates;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.apis.users.domain.valueobjects.PasswordHash;

import java.time.Instant;
import java.util.UUID;

/**
 * <p><strong>en-US:</strong> Validated persistence snapshot, including lifecycle history and version.</p>
 * <p><strong>pt-BR:</strong> Snapshot de persistência validado, incluindo histórico do ciclo de vida e versão.</p>
 */
public record UserState(UUID id, Email email, String displayName, UserStatus status,
                        Instant createdAt, Instant updatedAt, Instant deactivatedAt,
                        Instant deletionRequestedAt, Instant deletionScheduledAt,
                        UserStatus statusBeforeBlocking, UserStatus statusBeforeDeletion, Long version,
                        PasswordHash passwordHash, Instant passwordUpdatedAt) {

    public UserState {
        if (id == null || email == null || displayName == null || displayName.isBlank()
                || displayName.strip().length() > 100 || status == null || createdAt == null
                || updatedAt == null || updatedAt.isBefore(createdAt) || (version != null && version < 0)) {
            throw new InvalidUserDataException("Persisted user identity, timestamps, status, and version must be valid.");
        }
        if ((passwordHash == null) != (passwordUpdatedAt == null)
                || (passwordUpdatedAt != null && (passwordUpdatedAt.isBefore(createdAt) || passwordUpdatedAt.isAfter(updatedAt)))) {
            throw new InvalidUserDataException("Password hash and timestamp must be paired and within the user's history.");
        }
        displayName = displayName.strip();
        if (deactivatedAt != null && (deactivatedAt.isBefore(createdAt) || deactivatedAt.isAfter(updatedAt))) {
            throw new InvalidUserDataException("Deactivation time must be within the user's history.");
        }
        boolean scheduled = status == UserStatus.DELETION_SCHEDULED;
        if (scheduled) {
            if (deletionRequestedAt == null || deletionScheduledAt == null || statusBeforeDeletion == null
                    || statusBeforeDeletion == UserStatus.DELETION_SCHEDULED
                    || deletionRequestedAt.isBefore(createdAt) || deletionRequestedAt.isAfter(updatedAt)
                    || !deletionScheduledAt.equals(deletionRequestedAt.plus(User.DELETION_DELAY))) {
                throw new InvalidUserDataException("Scheduled deletion must preserve its previous state and 90-day delay.");
            }
        } else if (deletionRequestedAt != null || deletionScheduledAt != null || statusBeforeDeletion != null) {
            throw new InvalidUserDataException("Only scheduled users may contain deletion scheduling data.");
        }
        UserStatus effectiveStatus = scheduled ? statusBeforeDeletion : status;
        if (effectiveStatus == UserStatus.BLOCKED) {
            if (statusBeforeBlocking != UserStatus.PENDING && statusBeforeBlocking != UserStatus.ACTIVE) {
                throw new InvalidUserDataException("A blocked user must preserve the status preceding the block.");
            }
        } else if (statusBeforeBlocking != null) {
            throw new InvalidUserDataException("Only blocked users may contain a pre-block status.");
        }
        if (effectiveStatus == UserStatus.INACTIVE && deactivatedAt == null) {
            throw new InvalidUserDataException("An inactive user must contain a deactivation timestamp.");
        }
    }
}
