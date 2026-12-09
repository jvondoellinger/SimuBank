package com.jvond.simubank.architecture.fixtures.domain;

import com.jvond.simubank.apis.users.domain.aggregates.UserStatus;
import com.jvond.simubank.architecture.fixtures.external.ExternalFailure;
import com.jvond.simubank.architecture.fixtures.external.ExternalService;
import org.springframework.stereotype.Component;

import java.util.Optional;

public final class ForbiddenDependencies {
    private ForbiddenDependencies() {
    }

    public static class Field {
        private ExternalService service;
    }

    public static class MethodCall {
        public String execute() {
            return new ExternalService().execute();
        }
    }

    public static class GenericType {
        private Optional<ExternalService> service;
    }

    public static class Inheritance extends ExternalService {
    }

    @Component
    public static class FrameworkAnnotation {
    }

    public static class ThrownException {
        public void execute() throws ExternalFailure {
        }
    }

    public static class OtherDomain {
        private UserStatus status;
    }
}
