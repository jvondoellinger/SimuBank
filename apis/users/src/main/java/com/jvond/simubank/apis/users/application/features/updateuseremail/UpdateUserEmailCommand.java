package com.jvond.simubank.apis.users.application.features.updateuseremail;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.commands.Command;
import java.util.UUID;

public record UpdateUserEmailCommand(
	UUID userId,
	String email
) implements Command<User> {
}
