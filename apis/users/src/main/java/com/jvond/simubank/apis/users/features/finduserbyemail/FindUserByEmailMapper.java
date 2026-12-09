package com.jvond.simubank.apis.users.features.finduserbyemail;

import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.features.models.UserDetails;

public final class FindUserByEmailMapper {
    private FindUserByEmailMapper() { }
    public static FindUserByEmailQuery toQuery(FindUserByEmailRequest request) { return new FindUserByEmailQuery(request.email()); }
    public static FindUserByEmailResponse toResponse(User value) { return new FindUserByEmailResponse(UserDetails.from(value)); }
}
