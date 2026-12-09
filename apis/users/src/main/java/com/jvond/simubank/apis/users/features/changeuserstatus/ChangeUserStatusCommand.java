package com.jvond.simubank.apis.users.features.changeuserstatus;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.shared.commands.Command;
import java.util.UUID;

public record ChangeUserStatusCommand(UUID userId, UserAction action) implements Command<User> { }
