package io.github.trysac.hex_double_entry_ledger.domain;

import java.util.Currency;
import java.util.Objects;

/**
 * Signals an operation that mixes two different currencies.
 *
 * <p>Multi-currency conversion is out of scope: an amount, a posting and a journal entry always
 * belong to exactly one currency.
 */
public class CurrencyMismatchException extends LedgerException {

  private static final long serialVersionUID = 1L;

  /** Stable code of this failure. */
  public static final String CODE = "LEDGER_CURRENCY_MISMATCH";

  private final Currency expected;
  private final Currency actual;

  /**
   * Creates the exception.
   *
   * @param expected the currency the operation requires
   * @param actual the currency it received
   */
  public CurrencyMismatchException(Currency expected, Currency actual) {
    super(CODE, "currency mismatch: expected " + codeOf(expected) + " but got " + codeOf(actual));
    this.expected = Objects.requireNonNull(expected, "expected");
    this.actual = Objects.requireNonNull(actual, "actual");
  }

  /**
   * Returns the required currency.
   *
   * @return the expected currency
   */
  public Currency expected() {
    return expected;
  }

  /**
   * Returns the received currency.
   *
   * @return the actual currency
   */
  public Currency actual() {
    return actual;
  }

  private static String codeOf(Currency currency) {
    return currency == null ? "null" : currency.getCurrencyCode();
  }
}
