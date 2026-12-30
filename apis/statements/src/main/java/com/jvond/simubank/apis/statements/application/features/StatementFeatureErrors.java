package com.jvond.simubank.apis.statements.application.features;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestControllerAdvice(basePackages = "com.jvond.simubank.apis.statements.application.features")
public final class StatementFeatureErrors {
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> invalid() {
        return ResponseEntity.badRequest().body(Map.of("code", "INVALID_STATEMENT_PAGE"));
    }
}
