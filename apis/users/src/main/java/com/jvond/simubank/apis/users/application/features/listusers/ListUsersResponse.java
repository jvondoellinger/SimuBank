package com.jvond.simubank.apis.users.application.features.listusers;

import com.jvond.simubank.apis.users.application.models.UserDetails;
import java.util.List;

public record ListUsersResponse(List<UserDetails> users, int page, int size) { }
