package com.jvond.simubank.apis.users.features.processdeletions;
import jakarta.validation.constraints.*;
public record ProcessDeletionsRequest(@Min(1) @Max(500) int batchSize) { }
