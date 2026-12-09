package com.jvond.simubank.apis.users.features.listusers;

import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;

public record ListUsersRequest(UserStatus status, int page, int size) { }
