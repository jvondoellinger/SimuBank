package com.jvond.simubank.apis.users.application.features.verifyemail;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import jakarta.validation.constraints.Pattern;
public record VerifyEmailRequest(@NotNull UUID userId, @NotBlank @Pattern(regexp="[0-9]{8}") String code) { }
