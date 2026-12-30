package com.jvond.simubank.apis.users.domain.exceptions;

public class UserEmailAlreadyInUseException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public UserEmailAlreadyInUseException() {
        super("Email is already in use.");
    }
}
