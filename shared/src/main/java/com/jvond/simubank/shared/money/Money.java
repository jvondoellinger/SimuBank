package com.jvond.simubank.shared.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/**
 * <p><strong>en-US:</strong> Exact amount in the currency's minor units.</p>
 * <p><strong>pt-BR:</strong> Valor exato em unidades menores da moeda.</p>
 */
public record Money(long minorUnits, Currency currency) {
    public static final Currency BRL = Currency.getInstance("BRL");

    public static Money brl(long cents) {
        return new Money(cents, BRL);
    }

    public Money {
        Objects.requireNonNull(currency, "Currency is required.");
        if (currency.getDefaultFractionDigits() < 0) {
            throw new IllegalArgumentException("Currency requires a defined minor unit.");
        }
    }

    public static Money fromMajorUnits(BigDecimal amount, Currency currency) {
        Objects.requireNonNull(amount, "Amount is required.");
        int fractionDigits = currency.getDefaultFractionDigits();
        if (fractionDigits < 0) {
            throw new IllegalArgumentException("Currency requires a defined minor unit.");
        }
        return new Money(
            amount.movePointRight(fractionDigits).setScale(0, RoundingMode.UNNECESSARY).longValueExact(),
            currency);
    }

    public BigDecimal majorUnits() {
        return BigDecimal.valueOf(minorUnits, currency.getDefaultFractionDigits());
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
