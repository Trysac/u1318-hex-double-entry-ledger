package io.github.trysac.hex_double_entry_ledger.adapters.persistence;

import io.github.trysac.hex_double_entry_ledger.application.port.AccountRepository;
import io.github.trysac.hex_double_entry_ledger.application.port.JournalEntryRepository;
import io.github.trysac.hex_double_entry_ledger.domain.Account;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.JournalEntry;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Outbound adapter that keeps accounts and journal entries in memory.
 *
 * <p>Both maps are bounded: adding an entry to a full store evicts the oldest inserted key, so a
 * runaway producer cannot grow the heap without limit. The adapter is a reference implementation
 * for tests and demos; a persistent adapter implements the same ports.
 */
public final class InMemoryLedgerStore implements AccountRepository, JournalEntryRepository {

  /** Default number of accounts and of journal entries kept at the same time. */
  public static final int DEFAULT_MAX_ENTRIES = 10_000;

  private final int maxEntries;
  private final Map<AccountId, Account> accounts = new LinkedHashMap<>();
  private final Map<EntryId, JournalEntry> entries = new LinkedHashMap<>();

  /** Creates a store with {@value #DEFAULT_MAX_ENTRIES} slots per map. */
  public InMemoryLedgerStore() {
    this(DEFAULT_MAX_ENTRIES);
  }

  /**
   * Creates a store with the given capacity.
   *
   * @param maxEntries number of accounts and of journal entries kept at the same time
   * @throws InvalidLedgerInputException when the capacity is not positive
   */
  public InMemoryLedgerStore(int maxEntries) {
    if (maxEntries < 1) {
      throw new InvalidLedgerInputException(
          "LEDGER_STORE_CAPACITY", "the store capacity must be positive");
    }
    this.maxEntries = maxEntries;
  }

  /**
   * {@inheritDoc}
   *
   * @throws NullPointerException when the identifier is null
   */
  @Override
  public Optional<Account> findById(AccountId accountId) {
    Objects.requireNonNull(accountId, "accountId");
    return Optional.ofNullable(accounts.get(accountId));
  }

  /**
   * {@inheritDoc}
   *
   * @throws NullPointerException when the account is null
   */
  @Override
  public void save(Account account) {
    Objects.requireNonNull(account, "account");
    putBounded(accounts, account.id(), account);
  }

  /**
   * {@inheritDoc}
   *
   * @throws NullPointerException when the identifier is null
   */
  @Override
  public boolean existsById(EntryId entryId) {
    Objects.requireNonNull(entryId, "entryId");
    return entries.containsKey(entryId);
  }

  /**
   * {@inheritDoc}
   *
   * @throws NullPointerException when the identifier is null
   */
  @Override
  public Optional<JournalEntry> findById(EntryId entryId) {
    Objects.requireNonNull(entryId, "entryId");
    return Optional.ofNullable(entries.get(entryId));
  }

  /**
   * {@inheritDoc}
   *
   * @throws NullPointerException when the entry is null
   */
  @Override
  public void save(JournalEntry entry) {
    Objects.requireNonNull(entry, "entry");
    putBounded(entries, entry.entryId(), entry);
  }

  /**
   * {@inheritDoc}
   *
   * @return an immutable copy of the stored entries, oldest first
   */
  @Override
  public List<JournalEntry> findAll() {
    return List.copyOf(entries.values());
  }

  /**
   * Returns how many accounts are stored.
   *
   * @return the number of accounts
   */
  public int accountCount() {
    return accounts.size();
  }

  /**
   * Returns how many journal entries are stored.
   *
   * @return the number of entries
   */
  public int entryCount() {
    return entries.size();
  }

  private <K, V> void putBounded(Map<K, V> target, K key, V value) {
    if (!target.containsKey(key) && target.size() >= maxEntries) {
      Iterator<K> oldest = target.keySet().iterator();
      if (oldest.hasNext()) {
        oldest.next();
        oldest.remove();
      }
    }
    target.put(key, value);
  }
}
