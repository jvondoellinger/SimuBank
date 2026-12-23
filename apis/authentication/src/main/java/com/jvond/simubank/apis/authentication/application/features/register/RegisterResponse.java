package com.jvond.simubank.apis.authentication.application.features.register;
import java.util.UUID;
public record RegisterResponse(UUID userId, String status, boolean verificationRequested) {}
