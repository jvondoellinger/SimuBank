package com.jvond.simubank.apis.users.features.requestverification;
import com.jvond.simubank.shared.commands.Command;
import java.time.Instant;
import java.util.UUID;
public record RequestVerificationCommand(UUID userId) implements Command<Instant> { }
