package com.jvond.simubank.apis.users.application.features.verifyemail;

import com.jvond.simubank.apis.users.application.models.UserDetails;

public record VerifyEmailResponse(
	UserDetails user
) {
}
