package com.jvond.simubank.apis.authentication.adapters.security;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;

public final class SecurityAuthenticationFailure
    extends
        org.springframework.security.core.AuthenticationException {
    private final AuthenticationException.Reason reason;

    public SecurityAuthenticationFailure(AuthenticationException failure) {
        super(failure.reason().name());
        this.reason = failure.reason();
    }

    public AuthenticationException.Reason reason() {
        return reason;
    }
}
