package com.jvond.simubank.apis.authentication.application.features.listusersessions;
import com.jvond.simubank.apis.authentication.application.services.AuthenticationService;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import com.jvond.simubank.shared.queries.Query;
public record ListUserSessionsQuery(AuthenticationToken token, java.util.UUID userId)
    implements
        Query<java.util.List<AuthenticationService.SessionView>> {
    @Override
    public String toString() {
        return "ListUserSessionsQuery[redacted]";
    }
}
