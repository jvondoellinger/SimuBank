package com.jvond.simubank.apis.authentication.adapters.redis;

import com.jvond.simubank.shared.observability.OperationTelemetry;
import com.jvond.simubank.apis.authentication.configs.AuthenticationCookieProperties;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.util.List;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@Component
public final class AuthenticationRateLimiter {
    private final ReactiveStringRedisTemplate redis;
    private final AuthenticationCookieProperties settings;
    private final DefaultRedisScript<Long> script = new DefaultRedisScript<>(
        "local count=redis.call('INCR',KEYS[1]); if count==1 then redis.call('EXPIRE',KEYS[1],ARGV[1]) end; return count",
        Long.class);

    public AuthenticationRateLimiter(ReactiveStringRedisTemplate redis, AuthenticationCookieProperties settings) {
        this.redis = redis;
        this.settings = settings;
    }

    public Mono<Void> check(String bucket, String address) {
        return OperationTelemetry.measure("redis", "rate-limit",
            () -> redis
                .execute(script, List.of("simubank:auth:rate:" + bucket + ":" + address),
                    List.of(Long.toString(settings.rateWindow().toSeconds())))
                .single()
                .onErrorMap(error -> new AuthenticationException(AUTHENTICATION_UNAVAILABLE))
                .flatMap(count -> count > settings.maxRequests()
                    ? Mono.error(new AuthenticationException(TOO_MANY_ATTEMPTS))
                    : Mono.empty()));
    }
}
