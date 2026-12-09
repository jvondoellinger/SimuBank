package com.jvond.simubank.apis.users.application.features.listusers;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;
import java.util.List;

public final class ListUsersMapper {
    private ListUsersMapper() { }
    public static ListUsersQuery toQuery(ListUsersRequest request) { return new ListUsersQuery(request.status(), request.page(), request.size()); }
    public static ListUsersResponse toResponse(List<User> users, int page, int size) {
        return new ListUsersResponse(users.stream().map(UserDetails::from).toList(), page, size);
    }
}
