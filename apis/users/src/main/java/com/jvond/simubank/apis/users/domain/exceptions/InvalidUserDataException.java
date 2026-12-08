package com.jvond.simubank.apis.users.domain.exceptions;

public class InvalidUserDataException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    public InvalidUserDataException(String message) {
        super(message);
    }
}
