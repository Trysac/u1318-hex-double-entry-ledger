package io.github.trysac.hex_double_entry_ledger.domain;

import java.util.Objects;

/**
 * Signals a journal entry whose postings do not sum to zero.
 *
 * <p>Double entry is the core invariant of the ledger: every accepted entry moves value, never
 * creates or destroys it.
 */
public class UnbalancedEntryException extends LedgerException {

  private static final long serialVersionUID = 1L;

  /** Stable code of this failure. */
  public static final String CODE = "LEDGER_UNBALANCED_ENTRY";

  private final transient EntryId entryId;
  private final transient Money difference;

  /**
   * Creates the exception.
   *
   * @param entryId the rejected entry
   * @param difference the signed sum of the postings, never zero
   */
  public UnbalancedEntryException(EntryId entryId, Money difference) {
    super(CODE, "journal entry '" + entryId + "' does not balance: " + difference);
    this.entryId = Objects.requireNonNull(entryId, "entryId");
    this.difference = Objects.requireNonNull(difference, "difference");
  }

  /**
   * Returns the identifier of the rejected entry.
   *
   * @return the identifier
   */
  public EntryId entryId() {
    return entryId;
  }

  /**
   * Returns the signed sum of the postings.
   *
   * @return the difference that should have been zero
   */
  public Money difference() {
    return difference;
  }
}
