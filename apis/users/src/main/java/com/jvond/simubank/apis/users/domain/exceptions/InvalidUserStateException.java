package com.jvond.simubank.apis.users.domain.exceptions;

public class InvalidUserStateException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    public InvalidUserStateException(String message) {
        super(message);
    }
}
