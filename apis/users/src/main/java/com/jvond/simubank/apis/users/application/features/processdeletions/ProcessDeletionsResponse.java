package com.jvond.simubank.apis.users.application.features.processdeletions;
public record ProcessDeletionsResponse(
    int scanned,
    int deleted,
    int skipped,
    int failed,
    boolean batchLimitReached) {
}
