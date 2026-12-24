package com.jvond.simubank.shared.money;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class MoneyTest {
    @Test void exactMinorUnitConversionAndArithmetic() {
        Money amount = Money.fromMajorUnits(new BigDecimal("12.34"), "BRL");
        assertEquals(1234, amount.minorUnits());
        assertEquals(new BigDecimal("12.34"), amount.majorUnits());
        assertEquals(new Money(1300, "BRL"), amount.plus(new Money(66, "BRL")));
        assertEquals(new Money(1000, "BRL"), amount.minus(new Money(234, "BRL")));
    }

    @Test void rejectsRoundingOverflowCurrencyMismatchAndNonpositivePayments() {
        assertThrows(ArithmeticException.class, () -> Money.fromMajorUnits(new BigDecimal("1.001"), "BRL"));
        assertThrows(ArithmeticException.class, () -> new Money(Long.MAX_VALUE, "BRL").plus(new Money(1, "BRL")));
        assertThrows(IllegalArgumentException.class, () -> new Money(1, "BRL").minus(new Money(1, "USD")));
        assertThrows(IllegalArgumentException.class, () -> new Money(0, "BRL").requirePositive());
        assertThrows(IllegalArgumentException.class, () -> new Money(-1, "BRL").requirePositive());
    }
}
