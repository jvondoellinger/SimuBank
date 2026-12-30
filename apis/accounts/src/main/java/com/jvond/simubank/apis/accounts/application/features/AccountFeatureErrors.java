package com.jvond.simubank.apis.accounts.application.features;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestControllerAdvice(basePackages = "com.jvond.simubank.apis.accounts.application.features")
public final class AccountFeatureErrors {
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> invalid(IllegalArgumentException error, ServerHttpRequest request) {
        String code = error.getMessage();
        String fallback = request.getPath().value().contains("/scheduled-payments")
            ? "INVALID_SCHEDULE_REQUEST"
            : "INVALID_ACCOUNT_REQUEST";
        return ResponseEntity.badRequest()
            .body(Map.of("code", code != null && code.matches("[A-Z_]+") ? code : fallback));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, String>> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("code", "ACCOUNT_OPERATION_CONFLICT"));
    }
}
