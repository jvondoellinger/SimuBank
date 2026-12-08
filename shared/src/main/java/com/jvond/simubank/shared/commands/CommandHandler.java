package com.jvond.simubank.shared.commands;

import reactor.core.publisher.Mono;

/**
 * Contrato de execução reativa de comandos, sem definir o mecanismo de despacho.
 *
 * @param <T> tipo do resultado do comando
 */
@FunctionalInterface
public interface CommandHandler<T> {

    /**
     * @param command comando a executar
     * @return resultado reativo; falhas são sinalizadas pelo publisher
     */
    Mono<T> handle(Command<T> command);
}
