package com.jvond.simubank.apis.users.application.features.updateuseremail;

import com.jvond.simubank.apis.users.application.models.UserDetails;

public record UpdateUserEmailResponse(
	UserDetails user
) {
}
