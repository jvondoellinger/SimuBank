package com.jvond.simubank.apis.authentication.adapters.security;

import com.jvond.simubank.apis.authentication.application.exceptionhandlers.AuthenticationExceptionHandler;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

@Component
public final class SecurityErrorWriter {
    private final AuthenticationExceptionHandler errors;
    private final JsonMapper json = JsonMapper.builder().build();

    public SecurityErrorWriter(AuthenticationExceptionHandler errors) {
        this.errors = errors;
    }

    public Mono<Void> write(ServerWebExchange exchange, AuthenticationException.Reason reason) {
        var response = errors.handle(new AuthenticationException(reason));
        exchange.getResponse().setStatusCode(response.getStatusCode());
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        exchange.getResponse().getHeaders().setCacheControl("no-store");
        return exchange.getResponse()
            .writeWith(Mono
                .just(exchange.getResponse().bufferFactory().wrap(json.writeValueAsBytes(response.getBody()))));
    }
}
