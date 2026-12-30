package com.jvond.simubank.apis.users.application.features.changeuserpassword;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import java.util.UUID;
public final class ChangeUserPasswordMapper {
    private ChangeUserPasswordMapper() {
    }

    public static ChangeUserPasswordCommand toCommand(ChangeUserPasswordRequest request) {
        return new ChangeUserPasswordCommand(request.userId(), request.currentPassword(), request.newPassword());
    }

    public static ChangeUserPasswordResponse toResponse(User user) {
        return new ChangeUserPasswordResponse(user.getId(), user.getPasswordUpdatedAt().orElseThrow());
    }
}
