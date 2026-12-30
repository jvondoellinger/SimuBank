package com.jvond.simubank.apis.authentication.domain.exceptions;

public final class AuthenticationException extends RuntimeException {
    private final Reason reason;

    public AuthenticationException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }

    public enum Reason {
        INVALID_TOKEN,
        EXPIRED_TOKEN,
        TOKEN_REVOKED,
        INVALID_CREDENTIALS,
        EMAIL_NOT_VERIFIED,
        ACCOUNT_UNAVAILABLE,
        SESSION_NOT_FOUND,
        RENEWAL_NOT_DUE,
        TOO_MANY_ATTEMPTS,
        AUTHENTICATION_UNAVAILABLE,
        INVALID_REQUEST,
        ACCESS_DENIED
    }
}
