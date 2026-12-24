package com.jvond.simubank.apis.accounts.application.dispatch;

import com.jvond.simubank.apis.accounts.application.features.transfer.TransferCommand;
import com.jvond.simubank.apis.accounts.application.features.transfer.TransferHandler;
import com.jvond.simubank.apis.accounts.application.features.createschedule.CreateScheduleCommand;
import com.jvond.simubank.apis.accounts.application.features.createschedule.CreateScheduleHandler;
import com.jvond.simubank.apis.accounts.application.features.cancelschedule.CancelScheduleCommand;
import com.jvond.simubank.apis.accounts.application.features.cancelschedule.CancelScheduleHandler;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import com.jvond.simubank.shared.exceptions.CommandExecutionException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.Map;

@Component
public final class AccountsCommandDispatcher {
    private final Map<Class<?>, CommandHandler<?>> handlers;
    public AccountsCommandDispatcher(TransferHandler handler0,
            CreateScheduleHandler handler1,
            CancelScheduleHandler handler2) {
        handlers = Map.ofEntries(Map.entry(TransferCommand.class, handler0),
                Map.entry(CreateScheduleCommand.class, handler1),
                Map.entry(CancelScheduleCommand.class, handler2));
    }
    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Command<T> message) {
        return Mono.defer(() -> {
            if (message == null || !handlers.containsKey(message.getClass())) {
                return Mono.error(new CommandExecutionException("No registered command handler."));
            }
            return ((CommandHandler<T>) handlers.get(message.getClass())).handle(message);
        });
    }
}
