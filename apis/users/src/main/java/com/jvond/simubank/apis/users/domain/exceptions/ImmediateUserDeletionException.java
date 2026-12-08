package com.jvond.simubank.apis.users.domain.exceptions;

/** A user must be deactivated or scheduled for deletion instead of deleted directly. */
public class ImmediateUserDeletionException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    public ImmediateUserDeletionException() {
        super("Immediate user deletion is not allowed. Schedule deletion after 90 days or deactivate the user.");
    }
}
