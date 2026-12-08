package com.jvond.simubank.shared.repositories;

import com.jvond.simubank.shared.exceptions.RepositoryReadException;
import com.jvond.simubank.shared.exceptions.RepositoryWriteException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Contrato reativo de persistência, independente da tecnologia do adaptador.
 * Falhas técnicas de leitura são sinalizadas como {@link RepositoryReadException}
 * e de gravação ou exclusão como {@link RepositoryWriteException}, pelos publishers
 * retornados. Não encontrar uma entidade não é um erro.
 *
 * @param <T> tipo da entidade persistida
 * @param <Id> tipo do identificador da entidade
 */
public interface BaseRepository<T, Id> {

    /**
     * Persiste a entidade e emite sua representação resultante.
     * Falhas técnicas são sinalizadas com {@link RepositoryWriteException}.
     *
     * @param entity entidade a persistir
     * @return entidade persistida, incluindo valores atribuídos pela persistência
     */
    Mono<T> save(T entity);

    /**
     * Falhas técnicas são sinalizadas com {@link RepositoryReadException}.
     *
     * @param id identificador procurado
     * @return entidade encontrada, ou um Mono vazio se não existir
     */
    Mono<T> findById(Id id);

    /**
     * Falhas técnicas são sinalizadas com {@link RepositoryReadException}.
     *
     * @return entidades disponíveis, sem garantia de ordenação; pode ser vazio
     */
    Flux<T> findAll();

    /**
     * Falhas técnicas são sinalizadas com {@link RepositoryReadException}.
     *
     * @param id identificador procurado
     * @return true se existir uma entidade com o identificador; false caso contrário
     */
    Mono<Boolean> existsById(Id id);

    /**
     * Falhas técnicas são sinalizadas com {@link RepositoryWriteException}.
     *
     * @param id identificador da entidade a excluir
     * @return conclusão sem valor; também completa se a entidade não existir
     */
    Mono<Void> deleteById(Id id);
}
