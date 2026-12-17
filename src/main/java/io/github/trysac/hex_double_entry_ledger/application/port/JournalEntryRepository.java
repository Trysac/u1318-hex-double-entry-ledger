package io.github.trysac.hex_double_entry_ledger.application.port;

import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.JournalEntry;
import java.util.List;
import java.util.Optional;

/** Outbound port: stores journal entries, keyed by their idempotency key. */
public interface JournalEntryRepository {

  /**
   * Tells whether an entry has already been posted.
   *
   * @param entryId the idempotency key
   * @return true when the entry is stored
   */
  boolean existsById(EntryId entryId);

  /**
   * Finds an entry.
   *
   * @param entryId the idempotency key
   * @return the entry, or an empty optional when it does not exist
   */
  Optional<JournalEntry> findById(EntryId entryId);

  /**
   * Stores an entry.
   *
   * @param entry the entry to store
   */
  void save(JournalEntry entry);

  /**
   * Returns every stored entry.
   *
   * @return an immutable list of the entries, oldest first
   */
  List<JournalEntry> findAll();
}
