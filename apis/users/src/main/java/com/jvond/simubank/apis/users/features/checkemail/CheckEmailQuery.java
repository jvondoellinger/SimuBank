package com.jvond.simubank.apis.users.features.checkemail;

import com.jvond.simubank.shared.queries.Query;

public record CheckEmailQuery(String email) implements Query<Boolean> { }
