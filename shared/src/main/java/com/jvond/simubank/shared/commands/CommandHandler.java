package com.jvond.simubank.shared.commands;

import com.jvond.simubank.shared.exceptions.CommandExecutionException;
import reactor.core.publisher.Mono;

/**
 * Contrato de execução reativa de comandos, sem definir o mecanismo de despacho.
 *
 * @param <T> tipo do resultado do comando
 */
@FunctionalInterface
public interface CommandHandler<T> {

    /**
     * Falhas próprias da execução do comando são sinalizadas com
     * {@link CommandExecutionException}. Falhas de portas e exceções de domínio
     * podem preservar o tipo original, sem encapsulamento obrigatório.
     *
     * @param command comando a executar
     * @return resultado reativo; falhas são sinalizadas pelo publisher
     */
    Mono<T> handle(Command<T> command);
}
