package com.jvond.simubank.apis.users.features.dispatch;

import com.jvond.simubank.apis.users.features.createuser.CreateUserHandler;
import com.jvond.simubank.apis.users.features.createuser.CreateUserCommand;
import com.jvond.simubank.apis.users.features.updateuser.UpdateUserHandler;
import com.jvond.simubank.apis.users.features.updateuser.UpdateUserCommand;
import com.jvond.simubank.apis.users.features.changeuserstatus.ChangeUserStatusHandler;
import com.jvond.simubank.apis.users.features.changeuserstatus.ChangeUserStatusCommand;
import com.jvond.simubank.apis.users.features.scheduledeletion.ScheduleDeletionHandler;
import com.jvond.simubank.apis.users.features.scheduledeletion.ScheduleDeletionCommand;
import com.jvond.simubank.apis.users.features.canceldeletion.CancelDeletionHandler;
import com.jvond.simubank.apis.users.features.canceldeletion.CancelDeletionCommand;
import com.jvond.simubank.apis.users.features.requestverification.RequestVerificationHandler;
import com.jvond.simubank.apis.users.features.requestverification.RequestVerificationCommand;
import com.jvond.simubank.apis.users.features.verifyemail.VerifyEmailHandler;
import com.jvond.simubank.apis.users.features.verifyemail.VerifyEmailCommand;
import com.jvond.simubank.apis.users.features.processdeletions.ProcessDeletionsHandler;
import com.jvond.simubank.apis.users.features.processdeletions.ProcessDeletionsCommand;
import com.jvond.simubank.apis.users.features.changeuserpassword.ChangeUserPasswordCommand;
import com.jvond.simubank.apis.users.features.changeuserpassword.ChangeUserPasswordHandler;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import com.jvond.simubank.shared.exceptions.CommandExecutionException;
import reactor.core.publisher.Mono;
import org.springframework.stereotype.Component;

@Component
public final class UserCommandDispatcher {
    private final java.util.Map<Class<?>, CommandHandler<?>> handlers;
    public UserCommandDispatcher(CreateUserHandler createUser, UpdateUserHandler updateUser, ChangeUserStatusHandler changeUserStatus, ScheduleDeletionHandler scheduleDeletion, CancelDeletionHandler cancelDeletion, RequestVerificationHandler requestVerification, VerifyEmailHandler verifyEmail, ProcessDeletionsHandler processDeletions, ChangeUserPasswordHandler changeUserPassword) {
        handlers = java.util.Map.of(ChangeUserPasswordCommand.class, changeUserPassword,
                CreateUserCommand.class, createUser,
                UpdateUserCommand.class, updateUser,
                ChangeUserStatusCommand.class, changeUserStatus,
                ScheduleDeletionCommand.class, scheduleDeletion,
                CancelDeletionCommand.class, cancelDeletion,
                RequestVerificationCommand.class, requestVerification,
                VerifyEmailCommand.class, verifyEmail,
                ProcessDeletionsCommand.class, processDeletions);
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
