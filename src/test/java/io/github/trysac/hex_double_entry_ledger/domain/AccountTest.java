package io.github.trysac.hex_double_entry_ledger.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import org.junit.jupiter.api.Test;

class AccountTest {

  private static final Currency EUR = Currency.getInstance("EUR");
  private static final Currency USD = Currency.getInstance("USD");
  private static final Instant BOOKED_AT = Instant.parse("2024-01-01T00:00:00Z");
  private static final AccountId DEBIT = new AccountId("acc-debit");
  private static final AccountId CREDIT = new AccountId("acc-credit");

  @Test
  void appliesPostingsAndRaisesOneEventPerEntry() {
    Account account = Account.open(DEBIT, EUR);
    account.post(entry("E-1", DEBIT, "100.00"));
    account.post(entry("E-2", DEBIT, "50.00"));
    assertEquals(Money.of("150.00", "EUR"), account.balance());
    assertEquals(2, account.postings().size());
    assertEquals(2, account.pendingEvents().size());
    List<DomainEvent> events = account.pullEvents();
    assertEquals(2, events.size());
    assertTrue(account.pendingEvents().isEmpty());
    DomainEvent.EntryPosted last = (DomainEvent.EntryPosted) events.get(1);
    assertEquals(new EntryId("E-2"), last.entryId());
    assertEquals(Money.of("150.00", "EUR"), last.balanceAfter());
    assertEquals(BOOKED_AT, last.occurredAt());
  }

  @Test
  void rejectsEntriesThatDoNotTouchTheAccount() {
    Account account = Account.open(DEBIT, EUR);
    JournalEntry entry =
        new JournalEntry(
            new EntryId("E-3"),
            BOOKED_AT,
            "generated",
            List.of(
                Posting.debit(new AccountId("acc-other"), Money.of("10.00", "EUR")),
                Posting.credit(new AccountId("acc-third"), Money.of("10.00", "EUR"))));
    InvalidLedgerInputException error =
        assertThrows(InvalidLedgerInputException.class, () -> account.post(entry));
    assertEquals("LEDGER_ACCOUNT_NOT_IN_ENTRY", error.code());
    assertEquals(Money.zero(EUR), account.balance());
    assertThrows(NullPointerException.class, () -> account.post(null));
  }

  @Test
  void rejectsEntriesInAnotherCurrency() {
    Account account = Account.open(DEBIT, USD);
    JournalEntry entry = entry("E-4", DEBIT, "10.00");
    CurrencyMismatchException error =
        assertThrows(CurrencyMismatchException.class, () -> account.post(entry));
    assertEquals(USD, error.expected());
    assertEquals(EUR, error.actual());
  }

  @Test
  void restoresFromStoredPostings() {
    Account account = Account.open(DEBIT, EUR);
    account.post(entry("E-5", DEBIT, "25.00"));
    Account restored = Account.restore(DEBIT, EUR, account.postings());
    assertEquals(Money.of("25.00", "EUR"), restored.balance());
    assertTrue(restored.pendingEvents().isEmpty());
    assertThrows(
        NullPointerException.class, () -> Account.restore(DEBIT, null, account.postings()));
    assertThrows(NullPointerException.class, () -> Account.restore(DEBIT, EUR, null));
  }

  @Test
  void rejectsForeignPostingsWhenRestoring() {
    List<Posting> postings = List.of(Posting.debit(DEBIT, Money.of("1.00", "USD")));
    assertThrows(CurrencyMismatchException.class, () -> Account.restore(DEBIT, EUR, postings));
  }

  private static JournalEntry entry(String entryId, AccountId accountId, String amount) {
    AccountId other = accountId.equals(DEBIT) ? CREDIT : DEBIT;
    return new JournalEntry(
        new EntryId(entryId),
        BOOKED_AT,
        "generated",
        List.of(
            Posting.debit(accountId, Money.of(amount, "EUR")),
            Posting.credit(other, Money.of(amount, "EUR"))));
  }
}
