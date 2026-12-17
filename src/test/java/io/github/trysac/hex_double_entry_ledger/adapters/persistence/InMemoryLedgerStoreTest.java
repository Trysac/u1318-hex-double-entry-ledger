package io.github.trysac.hex_double_entry_ledger.adapters.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_double_entry_ledger.domain.Account;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.JournalEntry;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import io.github.trysac.hex_double_entry_ledger.domain.Posting;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import org.junit.jupiter.api.Test;

class InMemoryLedgerStoreTest {

  private static final Currency EUR = Currency.getInstance("EUR");
  private static final Instant BOOKED_AT = Instant.parse("2024-01-01T00:00:00Z");

  @Test
  void storesAndFindsAccounts() {
    InMemoryLedgerStore store = new InMemoryLedgerStore();
    Account account = Account.open(new AccountId("acc-1"), EUR);
    store.save(account);
    assertEquals(1, store.accountCount());
    assertTrue(store.findById(new AccountId("acc-1")).isPresent());
    assertFalse(store.findById(new AccountId("acc-2")).isPresent());
    store.saveAll(List.of(Account.open(new AccountId("acc-2"), EUR)));
    assertEquals(2, store.accountCount());
  }

  @Test
  void evictsTheOldestAccountWhenFull() {
    InMemoryLedgerStore store = new InMemoryLedgerStore(2);
    store.save(Account.open(new AccountId("acc-1"), EUR));
    store.save(Account.open(new AccountId("acc-2"), EUR));
    store.save(Account.open(new AccountId("acc-3"), EUR));
    assertEquals(2, store.accountCount());
    assertFalse(store.findById(new AccountId("acc-1")).isPresent());
    assertTrue(store.findById(new AccountId("acc-3")).isPresent());
    store.save(Account.open(new AccountId("acc-3"), EUR));
    assertEquals(2, store.accountCount());
  }

  @Test
  void storesAndFindsEntries() {
    InMemoryLedgerStore store = new InMemoryLedgerStore(1);
    store.save(entry("E-1"));
    assertTrue(store.existsById(new EntryId("E-1")));
    assertTrue(store.findById(new EntryId("E-1")).isPresent());
    assertFalse(store.findById(new EntryId("E-2")).isPresent());
    store.save(entry("E-2"));
    assertEquals(1, store.entryCount());
    assertFalse(store.existsById(new EntryId("E-1")));
    assertEquals(1, store.findAll().size());
  }

  @Test
  void rejectsInvalidCapacityAndNulls() {
    assertThrows(InvalidLedgerInputException.class, () -> new InMemoryLedgerStore(0));
    InMemoryLedgerStore store = new InMemoryLedgerStore();
    assertThrows(NullPointerException.class, () -> store.findById((AccountId) null));
    assertThrows(NullPointerException.class, () -> store.save((Account) null));
    assertThrows(NullPointerException.class, () -> store.findById((EntryId) null));
    assertThrows(NullPointerException.class, () -> store.existsById(null));
    assertThrows(NullPointerException.class, () -> store.save((JournalEntry) null));
    assertEquals(InMemoryLedgerStore.DEFAULT_MAX_ENTRIES, 10_000);
  }

  private static JournalEntry entry(String entryId) {
    return new JournalEntry(
        new EntryId(entryId),
        BOOKED_AT,
        "generated",
        List.of(
            Posting.debit(new AccountId("acc-1"), Money.of("10.00", "EUR")),
            Posting.credit(new AccountId("acc-2"), Money.of("10.00", "EUR"))));
  }
}
