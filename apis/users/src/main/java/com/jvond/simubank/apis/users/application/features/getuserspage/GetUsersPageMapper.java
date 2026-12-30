package com.jvond.simubank.apis.users.application.features.getuserspage;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.models.UserDetails;
import com.jvond.simubank.shared.pagination.Pagination;

public final class GetUsersPageMapper {
    private GetUsersPageMapper() {
    }

    public static GetUsersPageQuery toQuery(GetUsersPageRequest request) {
        return new GetUsersPageQuery(request.status(), request.page(), request.size());
    }

    public static GetUsersPageResponse toResponse(Pagination<User> pagination) {
        return new GetUsersPageResponse(new Pagination<>(
            pagination.items().stream().map(UserDetails::from).toList(), pagination.page(), pagination.size()));
    }
}
