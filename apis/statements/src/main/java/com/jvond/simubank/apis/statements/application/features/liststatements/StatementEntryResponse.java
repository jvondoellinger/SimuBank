package com.jvond.simubank.apis.statements.application.features.liststatements;

import java.time.Instant;
import java.util.UUID;

public record StatementEntryResponse(UUID referenceId, String category, String method, String actualMethod,
        String direction, long amount, long refundedAmount, String status, String description, Instant createdAt,
        Instant updatedAt, String currency) {
    @Override public String toString() { return "StatementEntryResponse[referenceId=" + referenceId + "]"; }
}
