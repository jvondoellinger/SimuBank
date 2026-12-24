package com.jvond.simubank.apis.clients.application.dispatch;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.apis.clients.application.features.createclient.CreateClientCommand;
import com.jvond.simubank.apis.clients.application.features.createclient.CreateClientHandler;
import com.jvond.simubank.apis.clients.application.features.requestclientchange.RequestClientChangeCommand;
import com.jvond.simubank.apis.clients.application.features.requestclientchange.RequestClientChangeHandler;
import com.jvond.simubank.apis.clients.application.features.confirmclientchange.ConfirmClientChangeCommand;
import com.jvond.simubank.apis.clients.application.features.confirmclientchange.ConfirmClientChangeHandler;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import com.jvond.simubank.shared.exceptions.CommandExecutionException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.Map;

@Component
public final class ClientsCommandDispatcher {
    private final Map<Class<?>, CommandHandler<?>> handlers;
    public ClientsCommandDispatcher(CreateClientHandler handler0,
            RequestClientChangeHandler handler1,
            ConfirmClientChangeHandler handler2) {
        handlers = Map.ofEntries(Map.entry(CreateClientCommand.class, handler0),
                Map.entry(RequestClientChangeCommand.class, handler1),
                Map.entry(ConfirmClientChangeCommand.class, handler2));
    }
    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Command<T> message) {
        return Mono.defer(() -> {
            if (message == null || !handlers.containsKey(message.getClass())) {
                return Mono.error(new CommandExecutionException("No registered command handler."));
            }
            return OperationTelemetry.measure("clients",
                    message.getClass().getSimpleName(), () -> ((CommandHandler<T>) handlers.get(message.getClass())).handle(message));
        });
    }
}
