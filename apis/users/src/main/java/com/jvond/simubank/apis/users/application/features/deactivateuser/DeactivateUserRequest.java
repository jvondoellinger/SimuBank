package com.jvond.simubank.apis.users.application.features.deactivateuser;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record DeactivateUserRequest(UUID userId) { }
