package io.github.trysac.hex_double_entry_ledger.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * An immutable amount of money in exactly one currency.
 *
 * <p>Amounts are always stored with scale {@value #SCALE} and rounded with {@link
 * RoundingMode#HALF_EVEN}, so equal amounts are also equal records. Mixing two currencies raises a
 * {@link CurrencyMismatchException} instead of silently converting.
 *
 * @param amount the value, always with scale {@value #SCALE}
 * @param currency the currency of the amount
 */
public record Money(BigDecimal amount, Currency currency) implements Comparable<Money> {

  /** Number of decimal places kept for every amount. */
  public static final int SCALE = 2;

  /** Rounding applied when an input carries more than {@value #SCALE} decimals. */
  public static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;

  /** Largest accepted scale of an input amount, which bounds the work a caller can force. */
  public static final int MAX_INPUT_SCALE = 18;

  /** Largest accepted absolute value. */
  public static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000000000.00");

  /** Currency used when a caller does not name one. */
  public static final String DEFAULT_CURRENCY_CODE = "EUR";

  /** Largest accepted length of a decimal text. */
  public static final int MAX_INPUT_LENGTH = 32;

  private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Za-z]{3}");

  /**
   * Creates an amount, rounding it to {@value #SCALE} decimals with {@link RoundingMode#HALF_EVEN}.
   *
   * @param amount the value, rounded to scale {@value #SCALE}
   * @param currency the currency of the amount
   * @throws InvalidLedgerInputException when the scale or the magnitude is out of range
   * @throws NullPointerException when an argument is null
   */
  public Money {
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(currency, "currency");
    if (amount.scale() > MAX_INPUT_SCALE) {
      throw new InvalidLedgerInputException(
          "LEDGER_AMOUNT_SCALE", "amount scale exceeds " + MAX_INPUT_SCALE);
    }
    if (amount.abs().compareTo(MAX_AMOUNT) > 0) {
      throw new InvalidLedgerInputException(
          "LEDGER_AMOUNT_RANGE",
          "amount "
              + InvalidLedgerInputException.abbreviate(amount.toString())
              + " exceeds "
              + MAX_AMOUNT.toPlainString());
    }
    amount = amount.setScale(SCALE, ROUNDING);
  }

  /**
   * Parses an amount from decimal text in the given currency.
   *
   * @param amount decimal text such as {@code 100.00}
   * @param currencyCode three-letter ISO 4217 code, case insensitive
   * @return the parsed amount
   * @throws InvalidLedgerInputException when the text or the code is invalid
   */
  public static Money of(String amount, String currencyCode) {
    return new Money(parseAmount(amount), parseCurrency(currencyCode));
  }

  /**
   * Creates an amount from a decimal value.
   *
   * @param amount the value
   * @param currency the currency
   * @return the amount
   */
  public static Money of(BigDecimal amount, Currency currency) {
    return new Money(amount, currency);
  }

  /**
   * Returns zero in the given currency.
   *
   * @param currency the currency
   * @return zero in that currency
   */
  public static Money zero(Currency currency) {
    return new Money(BigDecimal.ZERO, currency);
  }

  /**
   * Parses an ISO 4217 currency code.
   *
   * @param currencyCode three letters, case insensitive
   * @return the currency
   * @throws InvalidLedgerInputException when the code is malformed or unknown
   */
  public static Currency parseCurrency(String currencyCode) {
    Objects.requireNonNull(currencyCode, "currencyCode");
    if (!CURRENCY_CODE.matcher(currencyCode).matches()) {
      throw new InvalidLedgerInputException(
          "LEDGER_CURRENCY_CODE",
          "invalid currency code '" + InvalidLedgerInputException.abbreviate(currencyCode) + "'");
    }
    try {
      return Currency.getInstance(currencyCode.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException failure) {
      throw new InvalidLedgerInputException(
          "LEDGER_CURRENCY_CODE",
          "unknown currency code '" + InvalidLedgerInputException.abbreviate(currencyCode) + "'",
          failure);
    }
  }

  private static BigDecimal parseAmount(String text) {
    Objects.requireNonNull(text, "amount");
    String trimmed = text.strip();
    if (trimmed.isEmpty() || trimmed.length() > MAX_INPUT_LENGTH) {
      throw new InvalidLedgerInputException(
          "LEDGER_AMOUNT_FORMAT",
          "invalid amount '" + InvalidLedgerInputException.abbreviate(trimmed) + "'");
    }
    try {
      return new BigDecimal(trimmed);
    } catch (NumberFormatException failure) {
      throw new InvalidLedgerInputException(
          "LEDGER_AMOUNT_FORMAT",
          "invalid amount '" + InvalidLedgerInputException.abbreviate(trimmed) + "'",
          failure);
    }
  }

  /**
   * Adds another amount in the same currency.
   *
   * @param other the amount to add
   * @return the sum
   * @throws CurrencyMismatchException when the currencies differ
   */
  public Money plus(Money other) {
    Objects.requireNonNull(other, "other");
    requireSameCurrency(other);
    return new Money(amount.add(other.amount), currency);
  }

  /**
   * Subtracts another amount in the same currency.
   *
   * @param other the amount to subtract
   * @return the difference
   * @throws CurrencyMismatchException when the currencies differ
   */
  public Money minus(Money other) {
    Objects.requireNonNull(other, "other");
    requireSameCurrency(other);
    return new Money(amount.subtract(other.amount), currency);
  }

  /**
   * Returns the amount with the opposite sign.
   *
   * @return the negated amount
   */
  public Money negated() {
    return new Money(amount.negate(), currency);
  }

  /**
   * Returns the amount without its sign.
   *
   * @return the absolute amount
   */
  public Money absolute() {
    return amount.signum() < 0 ? new Money(amount.negate(), currency) : this;
  }

  /**
   * Tells whether the amount is zero.
   *
   * @return true when the amount is zero
   */
  public boolean isZero() {
    return amount.signum() == 0;
  }

  /**
   * Tells whether the amount is strictly positive.
   *
   * @return true when the amount is greater than zero
   */
  public boolean isPositive() {
    return amount.signum() > 0;
  }

  /**
   * Tells whether the amount is strictly negative.
   *
   * @return true when the amount is less than zero
   */
  public boolean isNegative() {
    return amount.signum() < 0;
  }

  /**
   * Returns the sign of the amount.
   *
   * @return -1, 0 or 1
   */
  public int signum() {
    return amount.signum();
  }

  /**
   * Returns the ISO 4217 code of the currency.
   *
   * @return the three-letter code
   */
  public String currencyCode() {
    return currency.getCurrencyCode();
  }

  /**
   * Compares the magnitude of two amounts in the same currency.
   *
   * @param other the amount to compare with
   * @return a negative number, zero or a positive number
   * @throws CurrencyMismatchException when the currencies differ
   */
  @Override
  public int compareTo(Money other) {
    Objects.requireNonNull(other, "other");
    requireSameCurrency(other);
    return amount.compareTo(other.amount);
  }

  /**
   * Renders the amount as decimal text followed by the currency code.
   *
   * @return a human readable representation
   */
  @Override
  public String toString() {
    return amount.toPlainString() + " " + currency.getCurrencyCode();
  }

  private void requireSameCurrency(Money other) {
    if (!currency.equals(other.currency)) {
      throw new CurrencyMismatchException(currency, other.currency);
    }
  }
}
