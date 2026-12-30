package com.jvond.simubank.apis.statements.adapters.persistence.r2dbc;

import com.jvond.simubank.apis.statements.domain.StatementEntry;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.relational.core.mapping.Table;

@Table(name = "statement_entries", schema = "simubank")
record StatementRow(UUID userId, UUID referenceId, String category, String method,
        String actualMethod, String direction, long amount, long refundedAmount, String status, String description,
        long version, Instant createdAt, Instant updatedAt) {
    StatementEntry toDomain() {
        return new StatementEntry(userId, referenceId, category, method, actualMethod, direction, amount,
                refundedAmount, status, description, version, createdAt, updatedAt);
    }

    @Override public String toString() { return "StatementRow[redacted]"; }
}
