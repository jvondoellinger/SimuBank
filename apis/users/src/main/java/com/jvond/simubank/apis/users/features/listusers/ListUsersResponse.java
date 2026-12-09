package com.jvond.simubank.apis.users.features.listusers;

import com.jvond.simubank.apis.users.features.models.UserDetails;
import java.util.List;

public record ListUsersResponse(List<UserDetails> users, int page, int size) { }
