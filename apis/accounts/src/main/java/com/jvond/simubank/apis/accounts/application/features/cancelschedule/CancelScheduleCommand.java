package com.jvond.simubank.apis.accounts.application.features.cancelschedule;

import java.util.UUID;
import com.jvond.simubank.shared.commands.Command;

public record CancelScheduleCommand(
	UUID userId,
	UUID id
) implements Command<Void> {
}
