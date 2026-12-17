package io.github.trysac.hex_double_entry_ledger.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * Something that happened inside the ledger and that the outside world may want to observe.
 *
 * <p>A sealed hierarchy: adding an event is a deliberate change of the domain, not an accident.
 */
public sealed interface DomainEvent permits DomainEvent.EntryPosted {

  /**
   * Returns the entry that caused the event.
   *
   * @return the entry identifier
   */
  EntryId entryId();

  /**
   * Returns the account the event is about.
   *
   * @return the account identifier
   */
  AccountId accountId();

  /**
   * Returns the signed amount applied to the account.
   *
   * @return the amount
   */
  Money amount();

  /**
   * Returns the balance of the account after the posting.
   *
   * @return the new balance
   */
  Money balanceAfter();

  /**
   * Returns when the entry was booked.
   *
   * @return the booking instant
   */
  Instant occurredAt();

  /**
   * A posting of a journal entry has been applied to an account.
   *
   * @param entryId the entry that was posted
   * @param accountId the account that changed
   * @param amount the signed amount applied
   * @param balanceAfter the balance after the posting
   * @param occurredAt when the entry was booked
   */
  record EntryPosted(
      EntryId entryId, AccountId accountId, Money amount, Money balanceAfter, Instant occurredAt)
      implements DomainEvent {

    /**
     * Creates the event.
     *
     * @param entryId the entry that was posted
     * @param accountId the account that changed
     * @param amount the signed amount applied
     * @param balanceAfter the balance after the posting
     * @param occurredAt when the entry was booked
     */
    public EntryPosted {
      Objects.requireNonNull(entryId, "entryId");
      Objects.requireNonNull(accountId, "accountId");
      Objects.requireNonNull(amount, "amount");
      Objects.requireNonNull(balanceAfter, "balanceAfter");
      Objects.requireNonNull(occurredAt, "occurredAt");
    }
  }
}
