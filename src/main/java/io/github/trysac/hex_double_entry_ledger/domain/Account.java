package io.github.trysac.hex_double_entry_ledger.domain;

import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;

/**
 * Aggregate root of the ledger: one account, its postings and its balance.
 *
 * <p>The aggregate enforces its own invariants, so an account can never hold a posting in another
 * currency and never silently loses a posting. Posting a journal entry also records the domain
 * events the entry produced; callers drain them with {@link #pullEvents()}.
 *
 * <p>Instances are mutable and not thread-safe: load, mutate and save an account inside one
 * transaction.
 */
public final class Account {

  private final AccountId id;
  private final Currency currency;
  private final List<Posting> postings;
  private final List<DomainEvent> pendingEvents;
  private Money balance;

  private Account(AccountId id, Currency currency, List<Posting> postings) {
    this.id = id;
    this.currency = currency;
    this.postings = new ArrayList<>(postings);
    this.pendingEvents = new ArrayList<>();
    Money total = Money.zero(currency);
    for (Posting posting : this.postings) {
      if (!posting.amount().currency().equals(currency)) {
        throw new CurrencyMismatchException(currency, posting.amount().currency());
      }
      total = total.plus(posting.amount());
    }
    this.balance = total;
  }

  /**
   * Opens an account with no postings.
   *
   * @param id the account identifier
   * @param currency the single currency the account accepts
   * @return the new account
   */
  public static Account open(AccountId id, Currency currency) {
    return new Account(
        Objects.requireNonNull(id, "id"), Objects.requireNonNull(currency, "currency"), List.of());
  }

  /**
   * Rebuilds an account from stored postings and recomputes its balance.
   *
   * @param id the account identifier
   * @param currency the currency of the account
   * @param postings the stored postings, oldest first
   * @return the rehydrated account, without pending events
   */
  public static Account restore(AccountId id, Currency currency, List<Posting> postings) {
    Objects.requireNonNull(postings, "postings");
    List<Posting> copy = new ArrayList<>(postings.size());
    for (Posting posting : postings) {
      if (posting == null) {
        throw new InvalidLedgerInputException(
            "LEDGER_POSTING_NULL", "postings must not contain null");
      }
      copy.add(posting);
    }
    return new Account(
        Objects.requireNonNull(id, "id"), Objects.requireNonNull(currency, "currency"), copy);
  }

  /**
   * Applies the leg of the entry that belongs to this account.
   *
   * @param entry a balanced journal entry that touches this account exactly once
   * @throws InvalidLedgerInputException when the entry has no leg for this account
   * @throws CurrencyMismatchException when the entry uses another currency
   */
  public void post(JournalEntry entry) {
    Objects.requireNonNull(entry, "entry");
    Posting leg = null;
    for (Posting candidate : entry.postings()) {
      if (candidate.accountId().equals(id)) {
        leg = candidate;
        break;
      }
    }
    if (leg == null) {
      throw new InvalidLedgerInputException(
          "LEDGER_ACCOUNT_NOT_IN_ENTRY",
          "entry '" + entry.entryId() + "' has no posting for account '" + id + "'");
    }
    if (!leg.amount().currency().equals(currency)) {
      throw new CurrencyMismatchException(currency, leg.amount().currency());
    }
    balance = balance.plus(leg.amount());
    postings.add(leg);
    pendingEvents.add(
        new DomainEvent.EntryPosted(entry.entryId(), id, leg.amount(), balance, entry.bookedAt()));
  }

  /**
   * Returns the account identifier.
   *
   * @return the identifier
   */
  public AccountId id() {
    return id;
  }

  /**
   * Returns the currency of the account.
   *
   * @return the currency
   */
  public Currency currency() {
    return currency;
  }

  /**
   * Returns the current balance.
   *
   * @return the balance, equal to the sum of the postings
   */
  public Money balance() {
    return balance;
  }

  /**
   * Returns an immutable snapshot of the postings.
   *
   * @return the postings, oldest first
   */
  public List<Posting> postings() {
    return List.copyOf(postings);
  }

  /**
   * Returns an immutable snapshot of the events not published yet.
   *
   * @return the pending events
   */
  public List<DomainEvent> pendingEvents() {
    return List.copyOf(pendingEvents);
  }

  /**
   * Removes and returns the events recorded since the last call.
   *
   * @return the events, oldest first
   */
  public List<DomainEvent> pullEvents() {
    List<DomainEvent> drained = List.copyOf(pendingEvents);
    pendingEvents.clear();
    return drained;
  }
}
