package com.jvond.simubank.shared.repositories;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Contrato reativo de persistência, independente da tecnologia do adaptador.
 * Falhas de persistência são sinalizadas pelos publishers retornados.
 *
 * @param <T> tipo da entidade persistida
 * @param <Id> tipo do identificador da entidade
 */
public interface BaseRepository<T, Id> {

    /**
     * Persiste a entidade e emite sua representação resultante.
     *
     * @param entity entidade a persistir
     * @return entidade persistida, incluindo valores atribuídos pela persistência
     */
    Mono<T> save(T entity);

    /**
     * @param id identificador procurado
     * @return entidade encontrada, ou um Mono vazio se não existir
     */
    Mono<T> findById(Id id);

    /**
     * @return entidades disponíveis, sem garantia de ordenação; pode ser vazio
     */
    Flux<T> findAll();

    /**
     * @param id identificador procurado
     * @return true se existir uma entidade com o identificador; false caso contrário
     */
    Mono<Boolean> existsById(Id id);

    /**
     * @param id identificador da entidade a excluir
     * @return conclusão sem valor; também completa se a entidade não existir
     */
    Mono<Void> deleteById(Id id);
}
