package com.jvond.simubank.apis.payments.application.features;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice(basePackages = "com.jvond.simubank.apis.payments.application.features")
public final class PaymentFeatureErrors {
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErrorResponse> invalid(IllegalArgumentException error) {
        String code = error.getMessage();
        return ResponseEntity.badRequest()
            .body(new ErrorResponse(code != null && code.matches("[A-Z_]+") ? code : "INVALID_PAYMENT_REQUEST"));
    }

    record ErrorResponse(String code) {
    }
}
