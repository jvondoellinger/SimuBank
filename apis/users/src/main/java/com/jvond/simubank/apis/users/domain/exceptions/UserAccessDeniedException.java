package com.jvond.simubank.apis.users.domain.exceptions;

public final class UserAccessDeniedException extends RuntimeException {
    public UserAccessDeniedException() {
        super("Access denied.");
    }
}
