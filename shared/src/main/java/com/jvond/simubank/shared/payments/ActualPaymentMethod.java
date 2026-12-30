package com.jvond.simubank.shared.payments;

// Dynamic Checkout can report methods that are not available as explicit requests.
public record ActualPaymentMethod(String value) {
    public ActualPaymentMethod {
        if (value == null || value.isBlank() || value.length() > 32
            || value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("INVALID_ACTUAL_PAYMENT_METHOD");
        }
    }

    public static ActualPaymentMethod of(PaymentMethod method) {
        return new ActualPaymentMethod(method.name());
    }

    public static ActualPaymentMethod fromNullable(String value) {
        return value == null ? null : new ActualPaymentMethod(value);
    }

    public static String codeOf(ActualPaymentMethod method) {
        return method == null ? null : method.value();
    }
}
