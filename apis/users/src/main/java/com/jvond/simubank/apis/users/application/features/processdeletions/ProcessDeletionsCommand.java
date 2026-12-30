package com.jvond.simubank.apis.users.application.features.processdeletions;

import com.jvond.simubank.shared.commands.Command;

public record ProcessDeletionsCommand(
	int batchSize
) implements Command<ProcessDeletionsResult> {
}
