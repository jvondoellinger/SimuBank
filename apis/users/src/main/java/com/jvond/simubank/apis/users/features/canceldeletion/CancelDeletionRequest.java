package com.jvond.simubank.apis.users.features.canceldeletion;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record CancelDeletionRequest(UUID userId) { }
