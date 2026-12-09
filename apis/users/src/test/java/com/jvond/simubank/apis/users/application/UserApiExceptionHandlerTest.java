package com.jvond.simubank.apis.users.application;

import com.jvond.simubank.apis.users.application.exceptionhandlers.UserApiExceptionHandler;
import com.jvond.simubank.shared.exceptions.RepositoryWriteException;
import io.r2dbc.spi.R2dbcDataIntegrityViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import static org.junit.jupiter.api.Assertions.*;

class UserApiExceptionHandlerTest {
    @Test
    void postgresDuplicateIsAConflictWithoutExposingDatabaseValues() {
        var error = new RepositoryWriteException("Could not persist user data.",
                new R2dbcDataIntegrityViolationException("private@example.invalid", "23505"));
        var result = new UserApiExceptionHandler().handle(error,
                MockServerWebExchange.from(MockServerHttpRequest.put("/api/users/email")));
        assertEquals(HttpStatus.CONFLICT, result.getStatusCode());
        assertEquals("USER_CONFLICT", result.getBody().getProperties().get("code"));
        assertFalse(result.getBody().toString().contains("private@example.invalid"));
    }

    @Test
    void otherConstraintFailuresRemainDependencyFailures() {
        var error = new RepositoryWriteException("Could not persist user data.",
                new R2dbcDataIntegrityViolationException("internal constraint details", "23514"));
        var result = new UserApiExceptionHandler().handle(error,
                MockServerWebExchange.from(MockServerHttpRequest.put("/api/users/email")));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, result.getStatusCode());
        assertFalse(result.getBody().toString().contains("internal constraint details"));
    }
}
