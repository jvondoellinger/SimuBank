package com.jvond.simubank.apis.users.features.scheduledeletion;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record ScheduleDeletionRequest(UUID userId) { }
