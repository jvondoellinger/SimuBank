package com.jvond.simubank.apis.users.domain.ports;

import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import reactor.core.publisher.Mono;
import java.util.UUID;

/**
 * <p><strong>en-US:</strong> Delivers verification emails without exposing codes in logs. Delivery failures emit EmailDeliveryException.</p>
 * <p><strong>pt-BR:</strong> Entrega e-mails de verificação sem expor códigos nos logs. Falhas de entrega emitem EmailDeliveryException.</p>
 */
public interface UserEmailSender {
    Mono<Void> sendVerification(UUID userId, Email email, String code);

    Mono<Void> sendDeletionCancellation(Email email, String code);

    Mono<Void> sendPasswordRecovery(Email email, String code);

    Mono<Void> sendPasswordRecovered(Email email);
}
