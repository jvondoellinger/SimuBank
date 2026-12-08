package com.jvond.simubank.shared.exceptions;

/**
 * <p><strong>en-US:</strong> Query execution failure, distinct from a missing result. Must be propagated as
 *     an error signal in the Mono returned by the handler.</p>
 *
 * <p><strong>pt-BR:</strong> Falha na execução de uma query, distinta da ausência de resultados. Deve ser
 *     propagada como sinal de erro no Mono retornado pelo handler.</p>
 */
public class QueryExecutionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public QueryExecutionException(String message) {
        super(message);
    }

    public QueryExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
