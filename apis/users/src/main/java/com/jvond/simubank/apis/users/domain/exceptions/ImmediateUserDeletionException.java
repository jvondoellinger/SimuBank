package com.jvond.simubank.apis.users.domain.exceptions;

/**
 * <p><strong>en-US:</strong> A user must be deactivated or scheduled for deletion instead of deleted
 *     directly.</p>
 *
 * <p><strong>pt-BR:</strong> Um usuário deve ser desativado ou ter a exclusão agendada, em vez de ser
 *     excluído diretamente.</p>
 */
public class ImmediateUserDeletionException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    public ImmediateUserDeletionException() {
        super("Immediate user deletion is not allowed. Schedule deletion after 90 days or deactivate the user.");
    }
}
