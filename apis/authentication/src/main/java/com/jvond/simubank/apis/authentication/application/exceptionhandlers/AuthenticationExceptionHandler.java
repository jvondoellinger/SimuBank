package com.jvond.simubank.apis.authentication.application.exceptionhandlers;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestControllerAdvice(basePackages = "com.jvond.simubank.apis.authentication.application.features")
public final class AuthenticationExceptionHandler {
    @ExceptionHandler({
            com.jvond.simubank.shared.identity.AccountRegistrationException.class,
            com.jvond.simubank.shared.exceptions.RepositoryReadException.class,
            com.jvond.simubank.shared.exceptions.RepositoryWriteException.class,
            com.jvond.simubank.shared.exceptions.PasswordHashingException.class,
            com.jvond.simubank.shared.exceptions.EmailDeliveryException.class
    })
    public ResponseEntity<ProblemDetail> handleAccountError(Exception error,
            org.springframework.web.server.ServerWebExchange exchange) {
        HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
        String code = "DEPENDENCY_UNAVAILABLE";
        if (error instanceof com.jvond.simubank.shared.identity.AccountRegistrationException registration) {
            status = registration.reason() == com.jvond.simubank.shared.identity.AccountRegistrationException.Reason.CONFLICT
                    ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
            code = status == HttpStatus.CONFLICT ? "USER_CONFLICT" : "INVALID_REQUEST";
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, status.getReasonPhrase());
        problem.setProperty("code", code);
        problem.setInstance(java.net.URI.create(exchange.getRequest().getPath().value()));
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(problem);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String,String>> handle(AuthenticationException error) {
        HttpStatus status = switch (error.reason()) {
            case INVALID_TOKEN, EXPIRED_TOKEN, TOKEN_REVOKED, INVALID_CREDENTIALS -> HttpStatus.UNAUTHORIZED;
            case EMAIL_NOT_VERIFIED, ACCOUNT_UNAVAILABLE, ACCESS_DENIED -> HttpStatus.FORBIDDEN;
            case SESSION_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case RENEWAL_NOT_DUE -> HttpStatus.CONFLICT;
            case TOO_MANY_ATTEMPTS -> HttpStatus.TOO_MANY_REQUESTS;
            case AUTHENTICATION_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            case INVALID_REQUEST -> HttpStatus.BAD_REQUEST;
        };
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(Map.of("code", error.reason().name()));
    }
}
