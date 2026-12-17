package io.github.trysac.hex_double_entry_ledger.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Identifier of a journal entry, used as the idempotency key of the ledger.
 *
 * <p>Posting the same entry identifier twice never posts the entry twice.
 *
 * @param value the identifier text
 */
public record EntryId(String value) implements Comparable<EntryId> {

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
  public EntryId {
    Objects.requireNonNull(value, "value");
    if (value.length() > MAX_LENGTH || !FORMAT.matcher(value).matches()) {
      throw new InvalidLedgerInputException(
          "LEDGER_ENTRY_ID",
          "invalid entry id '" + InvalidLedgerInputException.abbreviate(value) + "'");
    }
  }

  /**
   * Creates an identifier.
   *
   * @param value the identifier text
   * @return the identifier
   */
  public static EntryId of(String value) {
    return new EntryId(value);
  }

  /**
   * Compares two identifiers lexicographically.
   *
   * @param other the identifier to compare with
   * @return a negative number, zero or a positive number
   */
  @Override
  public int compareTo(EntryId other) {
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
