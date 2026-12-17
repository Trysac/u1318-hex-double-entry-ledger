package io.github.trysac.hex_double_entry_ledger.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import org.junit.jupiter.api.Test;

class MoneyTest {

  private static final Currency EUR = Currency.getInstance("EUR");
  private static final Currency USD = Currency.getInstance("USD");

  @Test
  void keepsScaleTwoAndRoundsHalfEven() {
    assertEquals(2, Money.SCALE);
    assertEquals(RoundingMode.HALF_EVEN, Money.ROUNDING);
    assertEquals(new BigDecimal("1.00"), new Money(new BigDecimal("1.005"), EUR).amount());
    assertEquals(new BigDecimal("1.02"), new Money(new BigDecimal("1.015"), EUR).amount());
    assertEquals(new BigDecimal("-1.02"), new Money(new BigDecimal("-1.015"), EUR).amount());
    assertEquals(new BigDecimal("2.50"), Money.of("2.5", "EUR").amount());
  }

  @Test
  void parsesAmountsAndCurrencyCodes() {
    Money money = Money.of("100.00", "eur");
    assertEquals(new BigDecimal("100.00"), money.amount());
    assertEquals(EUR, money.currency());
    assertEquals("EUR", money.currencyCode());
    assertEquals("100.00 EUR", money.toString());
    assertEquals(Money.DEFAULT_CURRENCY_CODE, "EUR");
  }

  @Test
  void rejectsMalformedAmounts() {
    assertThrows(InvalidLedgerInputException.class, () -> Money.of("", "EUR"));
    assertThrows(InvalidLedgerInputException.class, () -> Money.of("12,00", "EUR"));
    assertThrows(InvalidLedgerInputException.class, () -> Money.of("1.2.3", "EUR"));
    assertThrows(InvalidLedgerInputException.class, () -> Money.of("x".repeat(40), "EUR"));
    assertThrows(NullPointerException.class, () -> Money.of(null, "EUR"));
  }

  @Test
  void rejectsUnknownOrMalformedCurrencyCodes() {
    InvalidLedgerInputException error =
        assertThrows(InvalidLedgerInputException.class, () -> Money.of("1.00", "EURO"));
    assertEquals("LEDGER_CURRENCY_CODE", error.code());
    assertThrows(InvalidLedgerInputException.class, () -> Money.of("1.00", "XYZ"));
    assertThrows(NullPointerException.class, () -> Money.parseCurrency(null));
  }

  @Test
  void rejectsAmountsOutOfRange() {
    assertThrows(
        InvalidLedgerInputException.class,
        () -> new Money(new BigDecimal("1000000000001.00"), EUR));
    assertThrows(
        InvalidLedgerInputException.class, () -> new Money(new BigDecimal("1E+4000"), EUR));
    assertThrows(
        InvalidLedgerInputException.class,
        () -> new Money(new BigDecimal("0.0000000000000000001"), EUR));
    assertThrows(NullPointerException.class, () -> new Money(null, EUR));
    assertThrows(NullPointerException.class, () -> new Money(BigDecimal.ONE, null));
  }

  @Test
  void addsSubtractsAndComparesWithinOneCurrency() {
    Money hundred = Money.of("100.00", "EUR");
    Money one = Money.of("1.00", "EUR");
    assertEquals(Money.of("101.00", "EUR"), hundred.plus(one));
    assertEquals(Money.of("99.00", "EUR"), hundred.minus(one));
    assertTrue(hundred.compareTo(one) > 0);
    assertTrue(one.compareTo(hundred) < 0);
    assertEquals(0, hundred.compareTo(Money.of("100.00", "EUR")));
    assertThrows(NullPointerException.class, () -> hundred.plus(null));
    assertThrows(NullPointerException.class, () -> hundred.minus(null));
    assertThrows(NullPointerException.class, () -> hundred.compareTo(null));
  }

  @Test
  void mixingCurrenciesIsRejected() {
    Money euros = Money.of("100.00", "EUR");
    Money dollars = Money.of("100.00", "USD");
    CurrencyMismatchException error =
        assertThrows(CurrencyMismatchException.class, () -> euros.plus(dollars));
    assertEquals(CurrencyMismatchException.CODE, error.code());
    assertEquals(EUR, error.expected());
    assertEquals(USD, error.actual());
    assertThrows(CurrencyMismatchException.class, () -> euros.minus(dollars));
    assertThrows(CurrencyMismatchException.class, () -> euros.compareTo(dollars));
  }

  @Test
  void reportsItsSign() {
    Money zero = Money.zero(EUR);
    Money positive = Money.of("1.00", "EUR");
    Money negative = Money.of("-1.00", "EUR");
    assertTrue(zero.isZero());
    assertFalse(zero.isPositive());
    assertFalse(zero.isNegative());
    assertEquals(0, zero.signum());
    assertTrue(positive.isPositive());
    assertEquals(1, positive.signum());
    assertTrue(negative.isNegative());
    assertEquals(-1, negative.signum());
    assertEquals(Money.of("1.00", "EUR"), negative.negated());
    assertEquals(Money.of("1.00", "EUR"), negative.absolute());
    assertSame(positive, positive.absolute());
  }
}
