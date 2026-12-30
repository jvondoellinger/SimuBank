package com.jvond.simubank.apis.modulefixture;

import com.jvond.simubank.SimubankApplication;
import com.jvond.simubank.apis.users.domain.aggregates.User;
import com.jvond.simubank.apis.users.application.dispatch.UserQueryDispatcher;
import com.jvond.simubank.apis.users.application.features.getuser.GetUserQuery;
import com.jvond.simubank.shared.identity.AccountIdentityLookup;
import reactor.core.publisher.Mono;
import java.util.UUID;

public final class ModuleFixtures {
    public static class Allowed {
        AccountIdentityLookup accounts;
    }

    public static class OtherModuleField {
        User user;
    }

    public static class OtherModuleMethod {
        public Mono<?> query(UserQueryDispatcher dispatcher, UUID id) {
            return dispatcher.handle(new GetUserQuery(id));
        }
    }

    public static class OtherModuleGeneric {
        Mono<User> query() {
            return Mono.empty();
        }
    }

    public static class CompositionRoot {
        SimubankApplication application;
    }
}
