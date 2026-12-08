package com.jvond.simubank.shared.queries;

import reactor.core.publisher.Mono;

/**
 * Contrato de execução reativa de queries, sem definir o mecanismo de despacho.
 *
 * @param <T> tipo do resultado da consulta
 */
@FunctionalInterface
public interface QueryHandler<T> {

    /**
     * @param query consulta a executar
     * @return resultado reativo; falhas são sinalizadas pelo publisher
     */
    Mono<T> handle(Query<T> query);
}
