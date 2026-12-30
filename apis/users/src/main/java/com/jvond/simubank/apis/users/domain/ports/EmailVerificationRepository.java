package com.jvond.simubank.apis.users.domain.ports;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.entities.EmailVerification;
import reactor.core.publisher.Mono;
import java.util.UUID;

/**
 * <p><strong>en-US:</strong> Persists verification attempts against the expected user version. Completion atomically activates the user and consumes the challenge. Missing reads complete empty. Technical failures use shared repository exceptions.</p>
 * <p><strong>pt-BR:</strong> Persiste tentativas de verificação com a versão esperada do usuário. A conclusão ativa o usuário e consome o desafio atomicamente. Leituras sem resultado completam vazias. Falhas técnicas usam as exceptions compartilhadas de repositório.</p>
 */
public interface EmailVerificationRepository {
    Mono<EmailVerification> findByUserId(UUID userId);

    Mono<EmailVerification> save(User user, EmailVerification verification);

    Mono<User> complete(User user, EmailVerification verification);
}
