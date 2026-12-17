package io.github.trysac.hex_double_entry_ledger.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Identifier of an account.
 *
 * <p>The format is bounded and free of path or markup characters so identifiers can be used as
 * Kafka keys and as log fragments without escaping.
 *
 * @param value the identifier text
 */
public record AccountId(String value) implements Comparable<AccountId> {

  /** Largest accepted length of an identifier. */
  public static final int MAX_LENGTH = 64;

  private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:-]*");

  /**
   * Creates an identifier.
   *
   * @param value between 1 and {@value #MAX_LENGTH} characters, starting with a letter or a digit
   * @throws InvalidLedgerInputException when the format is invalid
   * @throws NullPointerException when the value is null
   */
  public AccountId {
    Objects.requireNonNull(value, "value");
    if (value.length() > MAX_LENGTH || !FORMAT.matcher(value).matches()) {
      throw new InvalidLedgerInputException(
          "LEDGER_ACCOUNT_ID",
          "invalid account id '" + InvalidLedgerInputException.abbreviate(value) + "'");
    }
  }

  /**
   * Creates an identifier.
   *
   * @param value the identifier text
   * @return the identifier
   */
  public static AccountId of(String value) {
    return new AccountId(value);
  }

  /**
   * Compares two identifiers lexicographically.
   *
   * @param other the identifier to compare with
   * @return a negative number, zero or a positive number
   */
  @Override
  public int compareTo(AccountId other) {
    return value.compareTo(Objects.requireNonNull(other, "other").value);
  }

  /**
   * Returns the identifier text.
   *
   * @return the text
   */
  @Override
  public String toString() {
    return value;
  }
}
