package com.jvond.simubank.apis.users.application.exceptionhandlers;
import com.jvond.simubank.apis.users.domain.exceptions.*;
import com.jvond.simubank.shared.exceptions.*;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ServerWebExchange;
import java.net.URI;
import io.r2dbc.spi.R2dbcException;
@RestControllerAdvice(basePackages = "com.jvond.simubank.apis.users.application.features")
public final class UserApiExceptionHandler {
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handle(Exception error, ServerWebExchange exchange) {
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        String code = "INTERNAL_ERROR";
        if (error instanceof UserAccessDeniedException) {
            status = HttpStatus.FORBIDDEN;
            code = "ACCESS_DENIED";
        } else if (error instanceof InvalidCurrentPasswordException) {
            status = HttpStatus.FORBIDDEN;
            code = "INVALID_CURRENT_PASSWORD";
        } else if (error instanceof VerificationException verification) {
            code = verification.getReason().name();
            status = switch (verification.getReason()) {
                case RATE_LIMITED, TOO_MANY_ATTEMPTS -> HttpStatus.TOO_MANY_REQUESTS;
                case EXPIRED, ALREADY_USED -> HttpStatus.GONE;
                default -> HttpStatus.BAD_REQUEST;
            };
        } else if (error instanceof InvalidUserStateException || error instanceof UserEmailAlreadyInUseException
            || isConflict(error)) {
            status = HttpStatus.CONFLICT;
            code = "USER_CONFLICT";
        } else if (error instanceof InvalidUserDataException || error instanceof ConstraintViolationException
            || error instanceof WebExchangeBindException || error instanceof IllegalArgumentException) {
            status = HttpStatus.BAD_REQUEST;
            code = "INVALID_REQUEST";
        } else if (error instanceof RepositoryReadException || error instanceof RepositoryWriteException
            || error instanceof EmailDeliveryException || error instanceof PasswordHashingException) {
            status = HttpStatus.SERVICE_UNAVAILABLE;
            code = "DEPENDENCY_UNAVAILABLE";
        } else if (error instanceof ErrorResponse response) {
            status = HttpStatus.valueOf(response.getStatusCode().value());
            code = "INVALID_REQUEST";
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, status.getReasonPhrase());
        problem.setProperty("code", code);
        problem.setInstance(URI.create(exchange.getRequest().getPath().value()));
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(problem);
    }

    private static boolean isConflict(Throwable error) {
        for (int depth = 0; error != null && depth < 20; depth++, error = error.getCause()) {
            if (error instanceof OptimisticLockingFailureException) {
                return true;
            }
            if (error instanceof R2dbcException sql && "23505".equals(sql.getSqlState())) {
                return true;
            }
        }
        return false;
    }
}
