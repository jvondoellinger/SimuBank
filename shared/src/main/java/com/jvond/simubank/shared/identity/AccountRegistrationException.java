package com.jvond.simubank.shared.identity;

public final class AccountRegistrationException extends RuntimeException {
    private final Reason reason;

    public AccountRegistrationException(Reason reason, Throwable cause) {
        super(reason.name(), cause);
        this.reason = reason;
    }

    public Reason reason() { return reason; }

    public enum Reason { INVALID_DATA, CONFLICT }
}
