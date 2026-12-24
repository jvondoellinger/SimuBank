package com.jvond.simubank.apis.statements.domain;

import java.time.Instant;
import java.util.UUID;

public record StatementEntry(UUID userId,UUID referenceId,String category,String method,String actualMethod,String direction,
                             long amount,long refundedAmount,String status,String description,long version,Instant createdAt,Instant updatedAt) {
    @Override public String toString(){return "StatementEntry[referenceId="+referenceId+",status="+status+"]";}
}
