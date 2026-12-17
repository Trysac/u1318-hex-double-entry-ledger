package io.github.trysac.hex_double_entry_ledger.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * An immutable, always balanced journal entry.
 *
 * <p>A value object with a hard invariant: its postings belong to one currency, touch distinct
 * accounts and sum to zero. An entry that breaks the invariant cannot exist, so downstream code
 * never has to re-check it.
 *
 * @param entryId the idempotency key of the entry
 * @param bookedAt when the entry is booked
 * @param description a short, non-sensitive description
 * @param postings the legs of the entry
 */
public record JournalEntry(
    EntryId entryId, Instant bookedAt, String description, List<Posting> postings) {

  /** Smallest number of postings of an entry. */
  public static final int MIN_POSTINGS = 2;

  /** Largest number of postings of an entry, which bounds the work a caller can force. */
  public static final int MAX_POSTINGS = 100;

  /** Largest accepted length of the description. */
  public static final int MAX_DESCRIPTION_LENGTH = 200;

  /**
   * Creates a journal entry and enforces the double-entry invariant.
   *
   * @param entryId the idempotency key of the entry
   * @param bookedAt when the entry is booked
   * @param description a short, non-sensitive description
   * @param postings between {@value #MIN_POSTINGS} and {@value #MAX_POSTINGS} legs
   * @throws UnbalancedEntryException when the postings do not sum to zero
   * @throws CurrencyMismatchException when the postings mix currencies
   * @throws InvalidLedgerInputException when the shape of the entry is invalid
   */
  public JournalEntry {
    Objects.requireNonNull(entryId, "entryId");
    Objects.requireNonNull(bookedAt, "bookedAt");
    Objects.requireNonNull(description, "description");
    Objects.requireNonNull(postings, "postings");
    if (description.length() > MAX_DESCRIPTION_LENGTH) {
      throw new InvalidLedgerInputException(
          "LEDGER_DESCRIPTION_LENGTH",
          "description exceeds " + MAX_DESCRIPTION_LENGTH + " characters");
    }
    if (postings.size() < MIN_POSTINGS || postings.size() > MAX_POSTINGS) {
      throw new InvalidLedgerInputException(
          "LEDGER_POSTING_COUNT",
          "a journal entry needs between " + MIN_POSTINGS + " and " + MAX_POSTINGS + " postings");
    }
    List<Posting> copy = new ArrayList<>(postings.size());
    for (Posting posting : postings) {
      if (posting == null) {
        throw new InvalidLedgerInputException(
            "LEDGER_POSTING_NULL", "postings must not contain null");
      }
      copy.add(posting);
    }
    Currency currency = copy.get(0).amount().currency();
    Money total = Money.zero(currency);
    Set<AccountId> seen = new HashSet<>();
    for (Posting posting : copy) {
      if (!posting.amount().currency().equals(currency)) {
        throw new CurrencyMismatchException(currency, posting.amount().currency());
      }
      if (!seen.add(posting.accountId())) {
        throw new InvalidLedgerInputException(
            "LEDGER_DUPLICATE_ACCOUNT",
            "account '" + posting.accountId() + "' appears more than once");
      }
      total = total.plus(posting.amount());
    }
    if (!total.isZero()) {
      throw new UnbalancedEntryException(entryId, total);
    }
    postings = List.copyOf(copy);
  }

  /**
   * Returns the single currency of the entry.
   *
   * @return the currency shared by every posting
   */
  public Currency currency() {
    return postings.get(0).amount().currency();
  }

  /**
   * Returns the signed amount this entry applies to one account.
   *
   * @param accountId the account to look up
   * @return the amount, zero when the entry does not touch the account
   */
  public Money amountFor(AccountId accountId) {
    Objects.requireNonNull(accountId, "accountId");
    Money total = Money.zero(currency());
    for (Posting posting : postings) {
      if (posting.accountId().equals(accountId)) {
        total = total.plus(posting.amount());
      }
    }
    return total;
  }
}
