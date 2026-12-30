package com.jvond.simubank.shared.payments;

public enum PaymentStatus {
    PENDING,
    REQUIRES_ACTION,
    PROCESSING,
    SUCCEEDED,
    FAILED,
    CANCELED,
    REFUND_PENDING,
    PARTIALLY_REFUNDED,
    REFUNDED,
    DISPUTED,
    REVIEW_REQUIRED
}
