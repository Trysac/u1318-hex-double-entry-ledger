package io.github.trysac.hex_double_entry_ledger.domain;

/**
 * Signals input that violates a ledger rule: a malformed identifier, an amount outside its range,
 * an unknown account or a document that cannot be decoded.
 *
 * <p>Messages never echo more than {@value #MAX_ECHOED_INPUT_LENGTH} characters of the offending
 * input.
 */
public class InvalidLedgerInputException extends LedgerException {

  private static final long serialVersionUID = 1L;

  /** Largest number of characters of the offending input kept in a message. */
  public static final int MAX_ECHOED_INPUT_LENGTH = 64;

  /**
   * Creates the exception.
   *
   * @param code stable, machine-readable code
   * @param message human readable description without sensitive data
   */
  public InvalidLedgerInputException(String code, String message) {
    super(code, message);
  }

  /**
   * Creates the exception with a cause.
   *
   * @param code stable, machine-readable code
   * @param message human readable description without sensitive data
   * @param cause the underlying failure
   */
  public InvalidLedgerInputException(String code, String message, Throwable cause) {
    super(code, message, cause);
  }

  /**
   * Truncates an offending input so it can appear in a message.
   *
   * @param value the input, may be null
   * @return at most {@value #MAX_ECHOED_INPUT_LENGTH} characters plus an ellipsis marker
   */
  public static String abbreviate(String value) {
    if (value == null) {
      return "null";
    }
    if (value.length() <= MAX_ECHOED_INPUT_LENGTH) {
      return value;
    }
    return value.substring(0, MAX_ECHOED_INPUT_LENGTH) + "...";
  }
}
