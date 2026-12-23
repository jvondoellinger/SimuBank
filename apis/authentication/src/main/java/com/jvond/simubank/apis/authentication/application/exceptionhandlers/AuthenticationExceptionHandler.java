package com.jvond.simubank.apis.authentication.application.exceptionhandlers;
import com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestControllerAdvice
public final class AuthenticationExceptionHandler {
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
