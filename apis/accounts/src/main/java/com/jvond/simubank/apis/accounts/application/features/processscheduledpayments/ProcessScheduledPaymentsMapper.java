package com.jvond.simubank.apis.accounts.application.features.processscheduledpayments;

import com.jvond.simubank.shared.jobs.JobQueue;

final class ProcessScheduledPaymentsMapper {
    private ProcessScheduledPaymentsMapper() {
    }

    static ProcessScheduledPaymentsResponse toResponse(JobQueue.DrainResult result) {
        return new ProcessScheduledPaymentsResponse(result.scanned(), result.completed(), result.skipped(),
            result.failed(), result.morePending());
    }
}
