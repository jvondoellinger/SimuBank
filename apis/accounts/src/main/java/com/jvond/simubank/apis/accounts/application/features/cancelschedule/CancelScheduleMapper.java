package com.jvond.simubank.apis.accounts.application.features.cancelschedule;

import java.util.UUID;
final class CancelScheduleMapper {
    private CancelScheduleMapper() {
    }

    static CancelScheduleCommand toCommand(UUID userId, UUID id) {
        return new CancelScheduleCommand(userId, id);
    }
}
