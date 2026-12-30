package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserState;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UserR2dbcMapperTest {
    @Test
    void persistenceRoundTripPreservesBlockAndScheduledDeletionHistory() {
        User user = User.register(UUID.randomUUID(), new Email("user@example.com"), "Test User");
        user.block();
        user.scheduleDeletion();
        UserR2dbcEntity entity = UserR2dbcMapper.toEntity(user);
        entity.version = 3L;
        User restored = UserR2dbcMapper.toDomain(entity);

        assertEquals(UserStatus.DELETION_SCHEDULED, restored.getStatus());
        assertFalse(restored.canAccess());
        assertEquals(3L, restored.snapshot().version());
        restored.cancelDeletion();
        assertEquals(UserStatus.BLOCKED, restored.getStatus());
        restored.unblock();
        assertEquals(UserStatus.PENDING, restored.getStatus());
    }

    @Test
    void timestampPrecisionKeepsTheFullDelayRelativeToTheStoredRequest() {
        Instant requested = Instant.parse("2026-01-01T00:00:00.123456789Z");
        User user = User.restore(new UserState(UUID.randomUUID(), new Email("user@example.com"), "Test User",
            UserStatus.DELETION_SCHEDULED, requested, requested, null, requested,
            requested.plus(User.DELETION_DELAY), null, UserStatus.PENDING, 0L, null, null));

        UserR2dbcEntity entity = UserR2dbcMapper.toEntity(user);
        assertEquals(requested.truncatedTo(ChronoUnit.MICROS), entity.deletionRequestedAt);
        assertEquals(requested.plus(User.DELETION_DELAY).truncatedTo(ChronoUnit.MICROS),
            entity.deletionScheduledAt);
        assertEquals(0, entity.deletionRequestedAt.getNano() % 1000);
        assertEquals(entity.deletionRequestedAt.plus(User.DELETION_DELAY), entity.deletionScheduledAt);
        assertEquals(requested.truncatedTo(ChronoUnit.MICROS), entity.createdAt);
        assertDoesNotThrow(() -> UserR2dbcMapper.toDomain(entity));
    }
}
