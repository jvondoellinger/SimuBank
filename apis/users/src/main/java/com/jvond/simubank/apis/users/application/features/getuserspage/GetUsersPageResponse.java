package com.jvond.simubank.apis.users.application.features.getuserspage;

import com.jvond.simubank.apis.users.application.models.UserDetails;
import com.jvond.simubank.shared.pagination.Pagination;

public record GetUsersPageResponse(
	Pagination<UserDetails> pagination
) {
}
