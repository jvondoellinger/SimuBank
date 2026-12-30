package com.jvond.simubank.apis.users.domain.ports;

import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import java.util.UUID;

/**
 * <p><strong>en-US:</strong> Generates eight-digit codes and computes user- and email-bound digests without persisting plaintext codes.</p>
 * <p><strong>pt-BR:</strong> Gera códigos de oito dígitos e calcula resumos vinculados ao usuário e e-mail sem persistir códigos em texto puro.</p>
 */
public interface VerificationCodes {
    String generate();

    String digest(UUID userId, Email email, String code);

    String deletionCancellationDigest(UUID userId, Email email, String code);

    String passwordRecoveryDigest(UUID userId, Email email, String code);
}
