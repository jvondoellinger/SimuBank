package com.jvond.simubank.shared.events;

import java.time.Instant;
import java.util.UUID;

public record ScheduledPaymentDue(UUID eventId,Instant occurredAt,UUID scheduleId,UUID userId,String method,
                                  UUID destinationAccount,long amount,String description) implements DomainEvent {
    @Override public String toString(){return "ScheduledPaymentDue[id="+scheduleId+",method="+method+"]";}
}
