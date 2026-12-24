package com.jvond.simubank.shared.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/** Exact monetary value expressed in the currency's minor units. */
public record Money(long minorUnits, String currency) {
    public Money {
        Objects.requireNonNull(currency, "Currency is required.");
        Currency unit = Currency.getInstance(currency);
        if (unit.getDefaultFractionDigits() < 0) {
            throw new IllegalArgumentException("Currency requires a defined minor unit.");
        }
    }

    public static Money fromMajorUnits(BigDecimal amount, String currency) {
        Objects.requireNonNull(amount, "Amount is required.");
        int fractionDigits = Currency.getInstance(currency).getDefaultFractionDigits();
        if (fractionDigits < 0) {
            throw new IllegalArgumentException("Currency requires a defined minor unit.");
        }
        return new Money(amount.movePointRight(fractionDigits)
                .setScale(0, RoundingMode.UNNECESSARY).longValueExact(), currency);
    }

    public BigDecimal majorUnits() {
        return BigDecimal.valueOf(minorUnits, Currency.getInstance(currency).getDefaultFractionDigits());
    }

    public Money plus(Money other) {
        requireSameCurrency(other);
        return new Money(Math.addExact(minorUnits, other.minorUnits), currency);
    }

    public Money minus(Money other) {
        requireSameCurrency(other);
        return new Money(Math.subtractExact(minorUnits, other.minorUnits), currency);
    }

    public Money requirePositive() {
        if (minorUnits <= 0) {
            throw new IllegalArgumentException("Amount must be positive.");
        }
        return this;
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other);
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException("Currencies must match.");
        }
    }
}
