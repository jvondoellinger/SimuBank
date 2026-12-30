package com.jvond.simubank.apis.authentication.adapters.redis;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.apis.authentication.configs.SessionProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import com.jvond.simubank.apis.authentication.domain.ports.SessionRegistry;
import com.jvond.simubank.apis.authentication.domain.valueobjects.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.*;

import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@Component
public final class RedisSessionRegistry implements SessionRegistry {
    private final ReactiveStringRedisTemplate redis;
    private final SessionProperties properties;
    private final JsonMapper json = JsonMapper.builder().build();
    private final DefaultRedisScript<String> script = new DefaultRedisScript<>();

    public RedisSessionRegistry(ReactiveStringRedisTemplate redis, SessionProperties properties) {
        this.redis = redis;
        this.properties = properties;
        script.setLocation(new ClassPathResource("redis/authentication-sessions.lua"));
        script.setResultType(String.class);
    }

    public Mono<Session> open(Session candidate) {
        return execute(candidate.userId(), "open", Map.of("session", candidate, "limit", properties.maxActive()))
            .map(result -> json.treeToValue(result.get("session"), Session.class));
    }

    public Mono<Session> rotate(AuthenticationToken previous, Session replacement) {
        return execute(previous.userId(), "rotate", Map.of("token", claims(previous), "session", replacement))
            .map(result -> json.treeToValue(result.get("session"), Session.class));
    }

    public Mono<Void> validate(AuthenticationToken token) {
        return execute(token.userId(), "validate", Map.of("token", claims(token))).then();
    }

    public Mono<Void> revoke(UUID userId, UUID sessionId) {
        return execute(userId, "revoke", Map.of("sessionId", sessionId.toString())).then();
    }

    public Mono<Void> erase(UUID userId) {
        return execute(userId, "erase", Map.of()).then();
    }

    public Mono<List<Session>> list(UUID userId) {
        return execute(userId, "list", Map.of()).map(result -> {
            List<Session> sessions = new ArrayList<>();
            result.get("sessions").forEach(node -> sessions.add(json.treeToValue(node, Session.class)));
            return List.copyOf(sessions);
        });
    }

    private Map<String, Object> claims(AuthenticationToken token) {
        return Map.of("sessionId", token.sessionId(), "tokenId", token.tokenId(), "sessionNumber",
            token.sessionNumber(), "accountVersion", token.accountVersion(), "kind", token.kind().name());
    }

    private Mono<JsonNode> execute(UUID userId, String operation, Map<String, ?> arguments) {
        return OperationTelemetry.measure("redis", operation, () -> Mono.defer(() -> {
            String prefix = "simubank:auth:{" + userId + "}:";
            return redis
                .execute(script, List.of(prefix + "sessions", prefix + "blacklist"), List.of(operation,
                    Long.toString(Instant.now().getEpochSecond()), json.writeValueAsString(arguments)))
                .single()
                .map(json::readTree)
                .flatMap(result -> {
                    String status = result.get("status").asText();
                    if ("OK".equals(status))
                        return Mono.just(result);
                    return Mono.error(new AuthenticationException(AuthenticationException.Reason.valueOf(status)));
                });
        })
            .onErrorMap(error -> !(error instanceof AuthenticationException),
                error -> new AuthenticationException(AUTHENTICATION_UNAVAILABLE)));
    }
}
