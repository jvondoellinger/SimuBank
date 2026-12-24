package com.jvond.simubank.shared.events;

import java.time.Instant;
import java.util.UUID;

public record PaymentStatusChanged(UUID eventId,Instant occurredAt,UUID paymentId,UUID userId,String method,
                                   String actualMethod,String direction,long amount,long refundedAmount,String status,long version,
                                   Instant createdAt,String description) implements DomainEvent {
    @Override public String toString(){return "PaymentStatusChanged[eventId="+eventId+",status="+status+"]";}
}
