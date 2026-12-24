package com.jvond.simubank.apis.accounts.domain.aggregates;

import java.time.Instant;
import java.util.UUID;

public record ScheduledPayment(UUID id,UUID userId,Method method,UUID destinationAccount,long amount,String description,
                               Instant dueAt,Status status,String failureCode,long paymentVersion) {
    public enum Method { INTERNAL_TRANSFER, CARD, CREDIT_CARD, DEBIT_CARD, PIX, BOLETO, APPLE_PAY, GOOGLE_PAY, DYNAMIC_CHECKOUT }
    public enum Status { SCHEDULED, DISPATCHED, WAITING_ACTION, PROCESSING, COMPLETED, FAILED, CANCELED, REVIEW_REQUIRED }
    public ScheduledPayment {
        if(id==null||userId==null||method==null||dueAt==null||status==null||amount<=0||description==null||description.isBlank()
                ||description.length()>140||description.chars().anyMatch(Character::isISOControl)||(method==Method.INTERNAL_TRANSFER)!=(destinationAccount!=null))
            throw new IllegalArgumentException("INVALID_SCHEDULED_PAYMENT");
        description=description.strip();
    }
    @Override public String toString(){return "ScheduledPayment[id="+id+",status="+status+"]";}
}
