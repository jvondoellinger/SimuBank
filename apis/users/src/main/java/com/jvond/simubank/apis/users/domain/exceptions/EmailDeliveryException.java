package com.jvond.simubank.apis.users.domain.exceptions;

public class EmailDeliveryException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public EmailDeliveryException(Throwable cause) { super("Could not send the verification email.", cause); }
}
