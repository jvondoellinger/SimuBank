package com.jvond.simubank.apis.users.application.features.deactivateuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.commands.Command;
import java.util.UUID;

public record DeactivateUserCommand(
	UUID userId
) implements Command<User> {
}
