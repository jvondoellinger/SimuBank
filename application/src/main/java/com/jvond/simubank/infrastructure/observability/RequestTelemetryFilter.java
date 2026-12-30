package com.jvond.simubank.infrastructure.observability;

import com.jvond.simubank.shared.observability.OperationTelemetry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
final class RequestTelemetryFilter implements WebFilter {
    private static final Logger LOG = LoggerFactory.getLogger(RequestTelemetryFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return Mono.defer(() -> {
            String id = UUID.randomUUID().toString();
            long start = System.nanoTime();
            exchange.getResponse().getHeaders().set("X-Request-Id", id);
            exchange.getResponse().beforeCommit(() -> {
                Object pattern = exchange.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
                var status = exchange.getResponse().getStatusCode();
                LOG.info("HTTP requestId={} method={} route={} status={} durationMs={}", id,
                    exchange.getRequest().getMethod(), pattern == null ? "unmapped" : pattern,
                    status == null ? 200 : status.value(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
                return Mono.empty();
            });
            return chain.filter(exchange).contextWrite(context -> context.put(OperationTelemetry.REQUEST_ID, id));
        });
    }
}
