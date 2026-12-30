package com.jvond.simubank.apis.accounts.adapters;

import com.jvond.simubank.shared.payments.PaymentMethod;

import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table(name = "scheduled_payments", schema = "simubank")
record ScheduleRow(
    @Id UUID id,
    UUID userId,
    PaymentMethod method,
    UUID destinationAccount,
    long amount,
    String description,
    Instant dueAt,
    ScheduledPayment.Status status,
    String failureCode,
    long paymentVersion) {
    ScheduledPayment toDomain() {
        return new ScheduledPayment(id, userId, method, destinationAccount, amount, description, dueAt, status,
            failureCode, paymentVersion);
    }

    @Override
    public String toString() {
        return "ScheduleRow[redacted]";
    }
}
