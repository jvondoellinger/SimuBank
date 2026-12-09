package com.jvond.simubank.shared.email;

import reactor.core.publisher.Mono;

/**
 * <p><strong>en-US:</strong> Shared email delivery port. Completion means provider acceptance;
 * failures emit EmailDeliveryException without exposing message contents or credentials.</p>
 * <p><strong>pt-BR:</strong> Porta compartilhada de envio de e-mail. A conclusão indica aceitação
 * pelo provedor; falhas emitem EmailDeliveryException sem expor conteúdo ou credenciais.</p>
 */
public interface EmailSender {
    Mono<Void> send(EmailMessage message);
}
