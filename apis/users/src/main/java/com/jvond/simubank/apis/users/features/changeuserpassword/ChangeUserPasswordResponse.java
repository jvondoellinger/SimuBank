package com.jvond.simubank.apis.users.features.changeuserpassword;
import java.time.Instant;
import java.util.UUID;
public record ChangeUserPasswordResponse(UUID userId, Instant passwordUpdatedAt) { }
