package com.jvond.simubank.apis.users.application.features.checkemail;

public final class CheckEmailMapper {
    private CheckEmailMapper() {
    }

    public static CheckEmailQuery toQuery(CheckEmailRequest request) {
        return new CheckEmailQuery(request.email());
    }

    public static CheckEmailResponse toResponse(Boolean value) {
        return new CheckEmailResponse(value);
    }
}
