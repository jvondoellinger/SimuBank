package com.jvond.simubank.apis.users.features.requestverification;
import java.time.Instant;
public record RequestVerificationResponse(Instant expiresAt) { }
