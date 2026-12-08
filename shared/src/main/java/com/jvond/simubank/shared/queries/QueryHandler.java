package com.jvond.simubank.shared.queries;

import com.jvond.simubank.shared.exceptions.QueryExecutionException;
import reactor.core.publisher.Mono;

/**
 * <p><strong>en-US:</strong> Reactive query execution contract without defining the dispatch mechanism.</p>
 *
 * <p><strong>pt-BR:</strong> Contrato de execução reativa de queries, sem definir o mecanismo de
 *     despacho.</p>
 *
 * @param <T> en-US: query result type; pt-BR: tipo do resultado da consulta
 */
@FunctionalInterface
public interface QueryHandler<T> {

    /**
     * <p><strong>en-US:</strong> Query execution failures are signaled with {@link QueryExecutionException}.
     *     Port failures may retain their original types without mandatory wrapping. A missing result
     *     completes the Mono empty and is not an error.</p>
     *
     * <p><strong>pt-BR:</strong> Falhas próprias da execução da query são sinalizadas com {@link
     *     QueryExecutionException}. Falhas de portas podem preservar o tipo original, sem encapsulamento
     *     obrigatório. Ausência de resultado completa o Mono vazio e não é um erro.</p>
     *
     * @param query en-US: query to execute; pt-BR: consulta a executar
     * @return en-US: reactive result, or an empty Mono when absent; failures are signaled by the publisher;
     *     pt-BR: resultado reativo, ou Mono vazio se não houver resultado; falhas são sinalizadas pelo
     *     publisher
     */
    Mono<T> handle(Query<T> query);
}
