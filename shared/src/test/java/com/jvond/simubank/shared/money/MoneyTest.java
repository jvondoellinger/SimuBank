package com.jvond.simubank.shared.money;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class MoneyTest {
    @Test
    void exactMinorUnitConversionAndArithmetic() {
        Money amount = Money.fromMajorUnits(new BigDecimal("12.34"), Money.BRL);
        assertEquals(1234, amount.minorUnits());
        assertEquals(new BigDecimal("12.34"), amount.majorUnits());
        assertEquals(new Money(1300, Money.BRL), amount.plus(new Money(66, Money.BRL)));
        assertEquals(new Money(1000, Money.BRL), amount.minus(new Money(234, Money.BRL)));
    }

    @Test
    void rejectsRoundingOverflowCurrencyMismatchAndNonpositivePayments() {
        assertThrows(ArithmeticException.class, () -> Money.fromMajorUnits(new BigDecimal("1.001"), Money.BRL));
        assertThrows(ArithmeticException.class,
            () -> new Money(Long.MAX_VALUE, Money.BRL).plus(new Money(1, Money.BRL)));
        assertThrows(IllegalArgumentException.class,
            () -> new Money(1, Money.BRL).minus(new Money(1, java.util.Currency.getInstance("USD"))));
        assertThrows(IllegalArgumentException.class, () -> new Money(0, Money.BRL).requirePositive());
        assertThrows(IllegalArgumentException.class, () -> new Money(-1, Money.BRL).requirePositive());
    }
}
