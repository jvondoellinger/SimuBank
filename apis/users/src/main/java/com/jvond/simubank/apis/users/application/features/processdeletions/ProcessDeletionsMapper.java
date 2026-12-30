package com.jvond.simubank.apis.users.application.features.processdeletions;
public final class ProcessDeletionsMapper {
    private ProcessDeletionsMapper() {
    }

    public static ProcessDeletionsCommand toCommand(ProcessDeletionsRequest request) {
        return new ProcessDeletionsCommand(request.batchSize());
    }

    public static ProcessDeletionsResponse toResponse(ProcessDeletionsResult result) {
        return new ProcessDeletionsResponse(result.scanned(), result.deleted(), result.skipped(), result.failed(),
            result.batchLimitReached());
    }
}
