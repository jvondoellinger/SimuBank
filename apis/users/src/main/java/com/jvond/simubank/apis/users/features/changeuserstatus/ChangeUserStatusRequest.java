package com.jvond.simubank.apis.users.features.changeuserstatus;

import jakarta.validation.constraints.*;

public record ChangeUserStatusRequest(@NotNull UserAction action) { }
