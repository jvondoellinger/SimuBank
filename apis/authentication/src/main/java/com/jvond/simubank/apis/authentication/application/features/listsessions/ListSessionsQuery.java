package com.jvond.simubank.apis.authentication.application.features.listsessions;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import com.jvond.simubank.shared.queries.Query;

public record ListSessionsQuery(
    AuthenticationToken token) implements Query<java.util.List<AuthenticationService.SessionView>> {
    @Override
    public String toString() {
        return "ListSessionsQuery[redacted]";
    }
}
