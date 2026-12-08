package com.jvond.simubank.shared.repositories;

import com.jvond.simubank.shared.exceptions.RepositoryReadException;
import com.jvond.simubank.shared.exceptions.RepositoryWriteException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * <p><strong>en-US:</strong> Reactive persistence contract independent of adapter technology. Technical read
 *     failures are signaled as {@link RepositoryReadException}, and write or deletion failures as {@link
 *     RepositoryWriteException}, by the returned publishers. A missing entity is not an error.</p>
 *
 * <p><strong>pt-BR:</strong> Contrato reativo de persistência, independente da tecnologia do adaptador.
 *     Falhas técnicas de leitura são sinalizadas como {@link RepositoryReadException} e de gravação ou
 *     exclusão como {@link RepositoryWriteException}, pelos publishers retornados. Não encontrar uma entidade
 *     não é um erro.</p>
 *
 * @param <T> en-US: persisted entity type; pt-BR: tipo da entidade persistida
 * @param <Id> en-US: entity identifier type; pt-BR: tipo do identificador da entidade
 */
public interface BaseRepository<T, Id> {

    /**
     * <p><strong>en-US:</strong> Persists the entity and emits its resulting representation. Technical
     *     failures are signaled with {@link RepositoryWriteException}.</p>
     *
     * <p><strong>pt-BR:</strong> Persiste a entidade e emite sua representação resultante. Falhas técnicas
     *     são sinalizadas com {@link RepositoryWriteException}.</p>
     *
     * @param entity en-US: entity to persist; pt-BR: entidade a persistir
     * @return en-US: persisted entity, including persistence-assigned values; pt-BR: entidade persistida,
     *     incluindo valores atribuídos pela persistência
     */
    Mono<T> save(T entity);

    /**
     * <p><strong>en-US:</strong> Technical failures are signaled with {@link RepositoryReadException}.</p>
     *
     * <p><strong>pt-BR:</strong> Falhas técnicas são sinalizadas com {@link RepositoryReadException}.</p>
     *
     * @param id en-US: identifier to look up; pt-BR: identificador procurado
     * @return en-US: entity found, or an empty Mono if absent; pt-BR: entidade encontrada, ou um Mono vazio
     *     se não existir
     */
    Mono<T> findById(Id id);

    /**
     * <p><strong>en-US:</strong> Technical failures are signaled with {@link RepositoryReadException}.</p>
     *
     * <p><strong>pt-BR:</strong> Falhas técnicas são sinalizadas com {@link RepositoryReadException}.</p>
     *
     * @return en-US: available entities without ordering guarantees; may be empty; pt-BR: entidades
     *     disponíveis, sem garantia de ordenação; pode ser vazio
     */
    Flux<T> findAll();

    /**
     * <p><strong>en-US:</strong> Technical failures are signaled with {@link RepositoryReadException}.</p>
     *
     * <p><strong>pt-BR:</strong> Falhas técnicas são sinalizadas com {@link RepositoryReadException}.</p>
     *
     * @param id en-US: identifier to look up; pt-BR: identificador procurado
     * @return en-US: true if an entity with the identifier exists; otherwise false; pt-BR: true se existir
     *     uma entidade com o identificador; false caso contrário
     */
    Mono<Boolean> existsById(Id id);

    /**
     * <p><strong>en-US:</strong> Technical failures are signaled with {@link RepositoryWriteException}.</p>
     *
     * <p><strong>pt-BR:</strong> Falhas técnicas são sinalizadas com {@link RepositoryWriteException}.</p>
     *
     * @param id en-US: identifier of the entity to delete; pt-BR: identificador da entidade a excluir
     * @return en-US: completion without a value, including when the entity is absent; pt-BR: conclusão sem
     *     valor; também completa se a entidade não existir
     */
    Mono<Void> deleteById(Id id);
}
