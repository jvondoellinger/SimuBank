package com.jvond.simubank.apis.users.application.features.blockuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.commands.Command;
import java.util.UUID;

public record BlockUserCommand(
	UUID userId
) implements Command<User> {
}
