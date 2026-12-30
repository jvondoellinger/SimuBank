package com.jvond.simubank.apis.users.application.dispatch;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.apis.users.application.features.createuser.CreateUserHandler;
import com.jvond.simubank.apis.users.application.features.registeruser.*;
import com.jvond.simubank.apis.users.application.features.createuser.CreateUserCommand;
import com.jvond.simubank.apis.users.application.features.updateuseremail.UpdateUserEmailHandler;
import com.jvond.simubank.apis.users.application.features.updateuseremail.UpdateUserEmailCommand;
import com.jvond.simubank.apis.users.application.features.blockuser.BlockUserCommand;
import com.jvond.simubank.apis.users.application.features.blockuser.BlockUserHandler;
import com.jvond.simubank.apis.users.application.features.unblockuser.UnblockUserCommand;
import com.jvond.simubank.apis.users.application.features.unblockuser.UnblockUserHandler;
import com.jvond.simubank.apis.users.application.features.deactivateuser.DeactivateUserCommand;
import com.jvond.simubank.apis.users.application.features.deactivateuser.DeactivateUserHandler;
import com.jvond.simubank.apis.users.application.features.scheduledeletion.ScheduleDeletionHandler;
import com.jvond.simubank.apis.users.application.features.scheduledeletion.ScheduleDeletionCommand;
import com.jvond.simubank.apis.users.application.features.requestdeletioncancellation.*;
import com.jvond.simubank.apis.users.application.features.confirmdeletioncancellation.*;
import com.jvond.simubank.apis.users.application.features.requestverification.RequestVerificationHandler;
import com.jvond.simubank.apis.users.application.features.requestverification.RequestVerificationCommand;
import com.jvond.simubank.apis.users.application.features.verifyemail.VerifyEmailHandler;
import com.jvond.simubank.apis.users.application.features.verifyemail.VerifyEmailCommand;
import com.jvond.simubank.apis.users.application.features.processdeletions.ProcessDeletionsHandler;
import com.jvond.simubank.apis.users.application.features.processdeletions.ProcessDeletionsCommand;
import com.jvond.simubank.apis.users.application.features.changeuserpassword.ChangeUserPasswordCommand;
import com.jvond.simubank.apis.users.application.features.changeuserpassword.ChangeUserPasswordHandler;
import com.jvond.simubank.apis.users.application.features.requestpasswordrecovery.RequestPasswordRecoveryCommand;
import com.jvond.simubank.apis.users.application.features.requestpasswordrecovery.RequestPasswordRecoveryHandler;
import com.jvond.simubank.apis.users.application.features.confirmpasswordrecovery.ConfirmPasswordRecoveryCommand;
import com.jvond.simubank.apis.users.application.features.confirmpasswordrecovery.ConfirmPasswordRecoveryHandler;
import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.commands.CommandHandler;
import com.jvond.simubank.shared.exceptions.CommandExecutionException;
import reactor.core.publisher.Mono;
import org.springframework.stereotype.Component;

@Component
public final class UserCommandDispatcher {
    private final java.util.Map<Class<?>, CommandHandler<?>> handlers;

    public UserCommandDispatcher(
        RegisterUserHandler registerUser,
        CreateUserHandler createUser,
        UpdateUserEmailHandler updateUserEmail,
        BlockUserHandler blockUser,
        UnblockUserHandler unblockUser,
        DeactivateUserHandler deactivateUser,
        ScheduleDeletionHandler scheduleDeletion,
        RequestDeletionCancellationHandler requestDeletionCancellation,
        ConfirmDeletionCancellationHandler confirmDeletionCancellation,
        RequestVerificationHandler requestVerification,
        VerifyEmailHandler verifyEmail,
        ProcessDeletionsHandler processDeletions,
        ChangeUserPasswordHandler changeUserPassword,
        RequestPasswordRecoveryHandler requestPasswordRecovery,
        ConfirmPasswordRecoveryHandler confirmPasswordRecovery) {
        handlers = java.util.Map.ofEntries(java.util.Map.entry(RegisterUserCommand.class, registerUser),
            java.util.Map.entry(ChangeUserPasswordCommand.class, changeUserPassword),
            java.util.Map.entry(RequestPasswordRecoveryCommand.class, requestPasswordRecovery),
            java.util.Map.entry(ConfirmPasswordRecoveryCommand.class, confirmPasswordRecovery),
            java.util.Map.entry(CreateUserCommand.class, createUser),
            java.util.Map.entry(UpdateUserEmailCommand.class, updateUserEmail),
            java.util.Map.entry(BlockUserCommand.class, blockUser),
            java.util.Map.entry(UnblockUserCommand.class, unblockUser),
            java.util.Map.entry(DeactivateUserCommand.class, deactivateUser),
            java.util.Map.entry(ScheduleDeletionCommand.class, scheduleDeletion),
            java.util.Map.entry(RequestDeletionCancellationCommand.class, requestDeletionCancellation),
            java.util.Map.entry(ConfirmDeletionCancellationCommand.class, confirmDeletionCancellation),
            java.util.Map.entry(RequestVerificationCommand.class, requestVerification),
            java.util.Map.entry(VerifyEmailCommand.class, verifyEmail),
            java.util.Map.entry(ProcessDeletionsCommand.class, processDeletions));
    }

    @SuppressWarnings("unchecked")
    public <T> Mono<T> handle(Command<T> message) {
        return Mono.defer(() -> {
            if (message == null || !handlers.containsKey(message.getClass())) {
                return Mono.error(new CommandExecutionException("No registered command handler."));
            }
            return OperationTelemetry.measure("users", message.getClass().getSimpleName(),
                () -> ((CommandHandler<T>) handlers.get(message.getClass())).handle(message));
        });
    }
}
