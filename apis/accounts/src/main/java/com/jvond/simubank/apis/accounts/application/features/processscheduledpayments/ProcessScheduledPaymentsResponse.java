package com.jvond.simubank.apis.accounts.application.features.processscheduledpayments;

public record ProcessScheduledPaymentsResponse(
    int scanned,
    int dispatched,
    int skipped,
    int failed,
    boolean morePending) {
}
