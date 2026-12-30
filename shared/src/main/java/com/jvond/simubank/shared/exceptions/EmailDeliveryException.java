package com.jvond.simubank.shared.exceptions;

/**
 * <p><strong>en-US:</strong> Technical email delivery failure, shared by all modules.</p>
 * <p><strong>pt-BR:</strong> Falha técnica de envio de e-mail, compartilhada entre os módulos.</p>
 */
public class EmailDeliveryException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public EmailDeliveryException(Throwable cause) {
        super("Could not send the email.", cause);
    }
}
