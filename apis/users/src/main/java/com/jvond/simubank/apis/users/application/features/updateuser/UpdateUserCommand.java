package com.jvond.simubank.apis.users.application.features.updateuser;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.commands.Command;
import java.util.UUID;

public record UpdateUserCommand(UUID userId, String email, String displayName) implements Command<User> { }
