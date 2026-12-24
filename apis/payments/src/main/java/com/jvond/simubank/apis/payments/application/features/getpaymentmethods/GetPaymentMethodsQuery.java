package com.jvond.simubank.apis.payments.application.features.getpaymentmethods;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import java.util.Map;
import com.jvond.simubank.shared.queries.Query;

public record GetPaymentMethodsQuery() implements Query<Map<Payment.Method, Boolean>> {
}
