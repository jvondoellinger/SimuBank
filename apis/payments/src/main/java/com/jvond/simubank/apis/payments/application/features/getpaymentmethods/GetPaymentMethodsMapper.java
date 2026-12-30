package com.jvond.simubank.apis.payments.application.features.getpaymentmethods;

final class GetPaymentMethodsMapper {
    private GetPaymentMethodsMapper() {
    }

    static GetPaymentMethodsQuery toQuery() {
        return new GetPaymentMethodsQuery();
    }
}
