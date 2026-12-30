package com.jvond.simubank.apis.users.application.features.unblockuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.commands.Command;
import java.util.UUID;

public record UnblockUserCommand(
	UUID userId
) implements Command<User> {
}
