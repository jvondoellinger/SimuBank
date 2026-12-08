package com.jvond.simubank.shared.commands;

import com.jvond.simubank.shared.exceptions.CommandExecutionException;
import reactor.core.publisher.Mono;

/**
 * <p><strong>en-US:</strong> Reactive command execution contract without defining the dispatch mechanism.</p>
 *
 * <p><strong>pt-BR:</strong> Contrato de execução reativa de comandos, sem definir o mecanismo de
 *     despacho.</p>
 *
 * @param <T> en-US: command result type; pt-BR: tipo do resultado do comando
 */
@FunctionalInterface
public interface CommandHandler<T> {

    /**
     * <p><strong>en-US:</strong> Command execution failures are signaled with {@link
     *     CommandExecutionException}. Port failures and domain exceptions may retain their original types
     *     without mandatory wrapping.</p>
     *
     * <p><strong>pt-BR:</strong> Falhas próprias da execução do comando são sinalizadas com {@link
     *     CommandExecutionException}. Falhas de portas e exceções de domínio podem preservar o tipo original,
     *     sem encapsulamento obrigatório.</p>
     *
     * @param command en-US: command to execute; pt-BR: comando a executar
     * @return en-US: reactive result; failures are signaled by the publisher; pt-BR: resultado reativo;
     *     falhas são sinalizadas pelo publisher
     */
    Mono<T> handle(Command<T> command);
}
