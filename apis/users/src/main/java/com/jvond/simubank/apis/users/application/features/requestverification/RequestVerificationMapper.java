package com.jvond.simubank.apis.users.application.features.requestverification;
import java.time.Instant;
public final class RequestVerificationMapper {
    private RequestVerificationMapper() {
    }

    public static RequestVerificationCommand toCommand(RequestVerificationRequest request) {
        return new RequestVerificationCommand(request.userId(), request.email());
    }

    public static RequestVerificationResponse toResponse(Instant expiry) {
        return new RequestVerificationResponse(expiry);
    }
}
