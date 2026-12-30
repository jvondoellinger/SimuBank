package com.jvond.simubank.apis.users.domain.ports;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * <p><strong>en-US:</strong> Removes only due scheduled users. The write must atomically recheck status, deadline, and version; false means the candidate is no longer eligible. Technical failures use shared repository exceptions.</p>
 * <p><strong>pt-BR:</strong> Remove somente usuários com exclusão agendada vencida. A escrita deve revalidar status, prazo e versão atomicamente; false indica candidato não elegível. Falhas técnicas usam as exceptions compartilhadas de repositório.</p>
 */
public interface UserDeletionRepository {
    Flux<User> findDueForDeletion(int limit);

    Mono<Boolean> deleteIfDue(User candidate);
}
