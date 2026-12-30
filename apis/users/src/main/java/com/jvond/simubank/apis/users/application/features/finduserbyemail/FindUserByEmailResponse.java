package com.jvond.simubank.apis.users.application.features.finduserbyemail;

import com.jvond.simubank.apis.users.application.models.UserDetails;

public record FindUserByEmailResponse(
	UserDetails user
) {
}
