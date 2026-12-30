package com.jvond.simubank.apis.users.domain.exceptions;

public class VerificationException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final Reason reason;

    public VerificationException(Reason reason) {
        super("Email verification failed: " + reason + ".");
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    public enum Reason {
        INVALID_CODE, EXPIRED, ALREADY_USED, TOO_MANY_ATTEMPTS, RATE_LIMITED, EMAIL_CHANGED
    }
}
