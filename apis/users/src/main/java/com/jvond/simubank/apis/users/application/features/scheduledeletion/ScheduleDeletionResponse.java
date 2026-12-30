package com.jvond.simubank.apis.users.application.features.scheduledeletion;

import com.jvond.simubank.apis.users.application.models.UserDetails;

public record ScheduleDeletionResponse(
	UserDetails user
) {
}
