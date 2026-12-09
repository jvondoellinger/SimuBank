package com.jvond.simubank.apis.users.application.features.requestverification;
import java.util.UUID;
import jakarta.validation.constraints.NotNull;
public record RequestVerificationRequest(@NotNull UUID userId) { }
