package com.jvond.simubank.apis.users.domain.ports;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.apis.users.domain.exceptions.ImmediateUserDeletionException;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.repositories.BaseRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

/**
 * <p><strong>en-US:</strong> User persistence port. Email lookups use the canonical Email value. Missing
 *     results complete empty; existence checks emit false. Adapters must enforce unique canonical emails and
 *     preserve the deletion guard. Read/write failures follow the shared repository exception contracts.</p>
 *
 * <p><strong>pt-BR:</strong> Porta de persistência de usuários. Buscas por e-mail usam o valor canônico
 *     Email. Resultados ausentes completam vazios; verificações de existência emitem false. Adaptadores devem
 *     garantir unicidade de e-mails canônicos e preservar a proteção de exclusão. Falhas de leitura/gravação
 *     seguem os contratos de exceptions do repositório compartilhado.</p>
 */
public interface UserRepository extends BaseRepository<User, UUID> {

    Mono<User> findByEmail(Email email);

    Mono<Boolean> existsByEmail(Email email);

    Flux<User> findByStatus(UserStatus status);

    Flux<User> findPage(UserStatus status, int page, int size);

    /**
     * <p><strong>en-US:</strong> Returns only scheduled users whose deletion date is at or before the
     *     cutoff.</p>
     *
     * <p><strong>pt-BR:</strong> Retorna somente usuários com exclusão agendada cuja data seja igual ou
     *     anterior ao limite.</p>
     */
    Flux<User> findDueForDeletion(Instant cutoff);

    /**
     * <p><strong>en-US:</strong> Direct deletion is forbidden, even through a BaseRepository reference. Use
     *     User.scheduleDeletion or User.deactivate and persist with save instead. Adapters must not replace
     *     this behavior with physical deletion.</p>
     *
     * <p><strong>pt-BR:</strong> A exclusão direta é proibida, inclusive por uma referência a BaseRepository.
     *     Use User.scheduleDeletion ou User.deactivate e persista com save. Adaptadores não devem substituir
     *     esse comportamento por exclusão física.</p>
     */
    @Override
    default Mono<Void> deleteById(UUID id) {
        return Mono.error(new ImmediateUserDeletionException());
    }
}
