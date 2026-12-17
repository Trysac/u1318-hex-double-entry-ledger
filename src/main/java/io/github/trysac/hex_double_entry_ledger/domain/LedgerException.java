package io.github.trysac.hex_double_entry_ledger.domain;

import java.util.Objects;

/**
 * Base class of every failure raised by the ledger.
 *
 * <p>Each instance carries a stable, machine-readable {@linkplain #code() code} so callers can
 * branch on the failure without parsing the message. Messages are written by the library and never
 * contain credentials, message bodies or more than 64 characters of the offending input.
 */
public class LedgerException extends IllegalArgumentException {

  private static final long serialVersionUID = 1L;

  private final String code;

  /**
   * Creates the exception.
   *
   * @param code stable, machine-readable code
   * @param message human readable description
   */
  public LedgerException(String code, String message) {
    super(message);
    this.code = Objects.requireNonNull(code, "code");
  }

  /**
   * Creates the exception with a cause.
   *
   * @param code stable, machine-readable code
   * @param message human readable description
   * @param cause the underlying failure, may be null
   */
  public LedgerException(String code, String message, Throwable cause) {
    super(message, cause);
    this.code = Objects.requireNonNull(code, "code");
  }

  /**
   * Returns the stable code of this failure.
   *
   * @return the code, never null
   */
  public final String code() {
    return code;
  }
}
