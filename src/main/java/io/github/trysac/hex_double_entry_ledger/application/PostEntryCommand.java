package io.github.trysac.hex_double_entry_ledger.application;

import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.JournalEntry;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import io.github.trysac.hex_double_entry_ledger.domain.Posting;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;

/**
 * Inbound command that asks the ledger to post one balanced journal entry.
 *
 * <p>The command is a plain data carrier: it becomes a {@link JournalEntry}, which enforces the
 * double-entry invariant, only when {@link #toJournalEntry()} is called.
 *
 * @param entryId the idempotency key
 * @param bookedAt when the entry is booked
 * @param description a short, non-sensitive description
 * @param currency the single currency of the entry
 * @param lines the legs of the command
 */
public record PostEntryCommand(
    EntryId entryId, Instant bookedAt, String description, Currency currency, List<Line> lines) {

  /**
   * Creates the command.
   *
   * @param entryId the idempotency key
   * @param bookedAt when the entry is booked
   * @param description a short, non-sensitive description
   * @param currency the single currency of the entry
   * @param lines between {@value JournalEntry#MIN_POSTINGS} and {@value JournalEntry#MAX_POSTINGS}
   *     legs
   */
  public PostEntryCommand {
    Objects.requireNonNull(entryId, "entryId");
    Objects.requireNonNull(bookedAt, "bookedAt");
    Objects.requireNonNull(description, "description");
    Objects.requireNonNull(currency, "currency");
    Objects.requireNonNull(lines, "lines");
    if (lines.size() < JournalEntry.MIN_POSTINGS || lines.size() > JournalEntry.MAX_POSTINGS) {
      throw new InvalidLedgerInputException(
          "LEDGER_COMMAND_LINES",
          "a command needs between "
              + JournalEntry.MIN_POSTINGS
              + " and "
              + JournalEntry.MAX_POSTINGS
              + " lines");
    }
    List<Line> copy = new ArrayList<>(lines.size());
    for (Line line : lines) {
      if (line == null) {
        throw new InvalidLedgerInputException("LEDGER_LINE_NULL", "lines must not contain null");
      }
      copy.add(line);
    }
    lines = List.copyOf(copy);
  }

  /**
   * Converts the command into a balanced journal entry.
   *
   * @return the journal entry
   * @throws io.github.trysac.hex_double_entry_ledger.domain.UnbalancedEntryException when the lines
   *     do not sum to zero
   */
  public JournalEntry toJournalEntry() {
    List<Posting> postings = new ArrayList<>(lines.size());
    for (Line line : lines) {
      postings.add(new Posting(line.accountId(), new Money(line.amount(), currency)));
    }
    return new JournalEntry(entryId, bookedAt, description, postings);
  }

  /**
   * One leg of the command: an account and a signed amount.
   *
   * @param accountId the account the amount is applied to
   * @param amount the signed amount, positive for a debit
   */
  public record Line(AccountId accountId, BigDecimal amount) {

    /**
     * Creates a leg.
     *
     * @param accountId the account the amount is applied to
     * @param amount the signed amount
     */
    public Line {
      Objects.requireNonNull(accountId, "accountId");
      Objects.requireNonNull(amount, "amount");
    }
  }
}
