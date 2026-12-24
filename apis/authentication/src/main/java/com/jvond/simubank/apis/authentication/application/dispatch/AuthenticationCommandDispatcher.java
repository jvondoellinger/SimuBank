package com.jvond.simubank.apis.authentication.application.dispatch;

import com.jvond.simubank.shared.observability.OperationTelemetry;
import com.jvond.simubank.apis.authentication.application.features.login.*;
import com.jvond.simubank.apis.authentication.application.features.refresh.*;
import com.jvond.simubank.apis.authentication.application.features.logout.*;
import com.jvond.simubank.apis.authentication.application.features.revokesession.*;
import com.jvond.simubank.apis.authentication.application.features.revokeusersession.*;
import com.jvond.simubank.shared.commands.*;
import com.jvond.simubank.shared.exceptions.CommandExecutionException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.Map;

@Component
public final class AuthenticationCommandDispatcher {
    private final Map<Class<?>, CommandHandler<?>> handlers;
    public AuthenticationCommandDispatcher(LoginHandler login, RefreshHandler refresh, LogoutHandler logout, RevokeSessionHandler revokesession, RevokeUserSessionHandler adminHandler) {
        handlers = Map.ofEntries(Map.entry(RevokeUserSessionCommand.class, adminHandler),
                Map.entry(LoginCommand.class, login),
                Map.entry(RefreshCommand.class, refresh),
                Map.entry(LogoutCommand.class, logout),
                Map.entry(RevokeSessionCommand.class, revokesession));
    }
    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Command<T> operation) {
        return Mono.defer(() -> {
            if (operation == null || !handlers.containsKey(operation.getClass()))
                return Mono.error(new CommandExecutionException("No registered authentication handler."));
            return OperationTelemetry.measure("authentication",
                    operation.getClass().getSimpleName(), () -> ((CommandHandler<T>) handlers.get(operation.getClass())).handle(operation));
        });
    }
}
