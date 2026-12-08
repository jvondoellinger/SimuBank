package com.jvond.simubank.shared.queries;

import com.jvond.simubank.shared.exceptions.QueryExecutionException;
import reactor.core.publisher.Mono;

/**
 * Contrato de execução reativa de queries, sem definir o mecanismo de despacho.
 *
 * @param <T> tipo do resultado da consulta
 */
@FunctionalInterface
public interface QueryHandler<T> {

    /**
     * Falhas próprias da execução da query são sinalizadas com
     * {@link QueryExecutionException}. Falhas de portas podem preservar o tipo
     * original, sem encapsulamento obrigatório. Ausência de resultado completa
     * o Mono vazio e não é um erro.
     *
     * @param query consulta a executar
     * @return resultado reativo, ou Mono vazio se não houver resultado;
     *         falhas são sinalizadas pelo publisher
     */
    Mono<T> handle(Query<T> query);
}
