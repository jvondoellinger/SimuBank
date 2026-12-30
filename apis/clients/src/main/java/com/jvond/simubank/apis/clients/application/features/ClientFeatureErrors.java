package com.jvond.simubank.apis.clients.application.features;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice(basePackages = "com.jvond.simubank.apis.clients.application.features")
public final class ClientFeatureErrors {
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErrorResponse> invalid(IllegalArgumentException error) {
        String code = error.getMessage();
        HttpStatus status = "CLIENT_CHANGE_RATE_LIMIT".equals(code) || "CLIENT_CODE_ATTEMPTS_EXCEEDED".equals(code)
            ? HttpStatus.TOO_MANY_REQUESTS
            : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status)
            .body(new ErrorResponse(code != null && code.matches("[A-Z_]+") ? code : "INVALID_CLIENT_DATA"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorResponse> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("CLIENT_CONFLICT"));
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<ErrorResponse> unavailable(IllegalStateException error) {
        if ("CLIENT_ALREADY_EXISTS".equals(error.getMessage()))
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("CLIENT_ALREADY_EXISTS"));
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ErrorResponse("CLIENT_SERVICE_UNAVAILABLE"));
    }

    record ErrorResponse(String code) {
    }
}
