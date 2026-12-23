package com.jvond.simubank.apis.users.domain.aggregates;

import java.util.EnumSet;
import java.util.Set;

/**
 * <p><strong>en-US:</strong> User lifecycle operations and the states that allow them.</p>
 *
 * <p><strong>pt-BR:</strong> Operações do ciclo de vida do usuário e os estados que as permitem.</p>
 */
public enum UserOperation {
    CREATE_PASSWORD(UserStatus.PENDING, UserStatus.ACTIVE),
    CHANGE_PASSWORD(UserStatus.PENDING, UserStatus.ACTIVE),
    RECOVER_PASSWORD(UserStatus.ACTIVE),
    UPDATE_EMAIL(UserStatus.PENDING, UserStatus.ACTIVE),
    ACTIVATE(UserStatus.PENDING, UserStatus.INACTIVE),
    BLOCK(UserStatus.PENDING, UserStatus.ACTIVE),
    UNBLOCK(UserStatus.BLOCKED),
    DEACTIVATE(UserStatus.PENDING, UserStatus.ACTIVE),
    SCHEDULE_DELETION(UserStatus.PENDING, UserStatus.ACTIVE, UserStatus.BLOCKED, UserStatus.INACTIVE),
    CANCEL_DELETION(UserStatus.DELETION_SCHEDULED);

    private final Set<UserStatus> allowedStatuses;

    UserOperation(UserStatus first, UserStatus... remaining) {
        allowedStatuses = Set.copyOf(EnumSet.of(first, remaining));
    }

    public boolean isAllowedFor(UserStatus status) {
        return allowedStatuses.contains(status);
    }
}
