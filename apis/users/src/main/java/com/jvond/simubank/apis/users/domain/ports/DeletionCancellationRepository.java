package com.jvond.simubank.apis.users.domain.ports;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.entities.PasswordRecovery;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import reactor.core.publisher.Mono;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * <p><strong>en-US:</strong> Executes recovery operations within a transaction holding the account row lock.</p>
 * <p><strong>pt-BR:</strong> Executa operaÃ§Ãµes de recuperaÃ§Ã£o em transaÃ§Ã£o com bloqueio da linha da conta.</p>
 */
public interface DeletionCancellationRepository {
    <T> Mono<T> withLockedAccount(Email email, BiFunction<User, Optional<PasswordRecovery>, Mono<T>> operation);

    Mono<PasswordRecovery> save(PasswordRecovery recovery);

    Mono<User> complete(User user, PasswordRecovery recovery);
}
