package com.jvond.simubank.apis.statements.application.features.getstatementhistory;

import java.time.Instant;
public record GetStatementHistoryResponse(String category, long version, String status, long refundedAmount, Instant occurredAt) {
}
