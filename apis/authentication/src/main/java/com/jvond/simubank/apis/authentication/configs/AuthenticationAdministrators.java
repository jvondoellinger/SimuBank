package com.jvond.simubank.apis.authentication.configs;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.apis.authentication.domain.valueobjects.AuthenticationToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.*;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.ACCESS_DENIED;

@Component
public final class AuthenticationAdministrators {
    private final Set<UUID> ids;

    public AuthenticationAdministrators(
        @Value("${authentication.http.administrator-ids:}") String administratorIds) {
        Set<UUID> parsed = new HashSet<>();
        for (String id : administratorIds.split(","))
            if (!id.isBlank())
                parsed.add(UUID.fromString(id.strip()));
        ids = Set.copyOf(parsed);
    }

    public boolean contains(UUID userId) {
        return ids.contains(userId);
    }

    public AuthenticationToken require(AuthenticationToken token) {
        if (!contains(token.userId()))
            throw new AuthenticationException(ACCESS_DENIED);
        return token;
    }
}
