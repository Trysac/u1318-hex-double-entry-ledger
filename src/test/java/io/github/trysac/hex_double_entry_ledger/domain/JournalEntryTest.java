package io.github.trysac.hex_double_entry_ledger.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import org.junit.jupiter.api.Test;

class JournalEntryTest {

  private static final Currency EUR = Currency.getInstance("EUR");
  private static final Currency USD = Currency.getInstance("USD");
  private static final Instant BOOKED_AT = Instant.parse("2024-01-01T00:00:00Z");
  private static final AccountId DEBIT = new AccountId("acc-debit");
  private static final AccountId CREDIT = new AccountId("acc-credit");

  @Test
  void rejectsUnbalancedEntry() {
    List<Posting> postings =
        List.of(
            Posting.debit(DEBIT, Money.of("100.00", "EUR")),
            Posting.credit(CREDIT, Money.of("99.99", "EUR")));
    UnbalancedEntryException error =
        assertThrows(
            UnbalancedEntryException.class,
            () -> new JournalEntry(new EntryId("E-1"), BOOKED_AT, "unbalanced", postings));
    assertEquals(UnbalancedEntryException.CODE, error.code());
    assertEquals(new EntryId("E-1"), error.entryId());
    assertEquals(Money.of("0.01", "EUR"), error.difference());
  }

  @Test
  void acceptsABalancedEntry() {
    JournalEntry entry = entry("E-2", postings("100.00"));
    assertEquals(new EntryId("E-2"), entry.entryId());
    assertEquals(EUR, entry.currency());
    assertEquals(2, entry.postings().size());
    assertEquals(Money.of("100.00", "EUR"), entry.amountFor(DEBIT));
    assertEquals(Money.of("-100.00", "EUR"), entry.amountFor(CREDIT));
    assertEquals(Money.zero(EUR), entry.amountFor(new AccountId("acc-other")));
    assertTrue(entry.postings().get(0).isDebit());
    assertFalse(entry.postings().get(1).isDebit());
  }

  @Test
  void rejectsMixedCurrencies() {
    List<Posting> postings =
        List.of(
            Posting.debit(DEBIT, Money.of("100.00", "EUR")),
            Posting.credit(CREDIT, Money.of("100.00", USD.getCurrencyCode())));
    assertThrows(
        CurrencyMismatchException.class,
        () -> new JournalEntry(new EntryId("E-3"), BOOKED_AT, "mixed", postings));
  }

  @Test
  void rejectsInvalidShapes() {
    assertThrows(
        InvalidLedgerInputException.class,
        () ->
            new JournalEntry(
                new EntryId("E-4"),
                BOOKED_AT,
                "single",
                List.of(Posting.debit(DEBIT, Money.of("1.00", "EUR")))));
    assertThrows(
        InvalidLedgerInputException.class,
        () ->
            new JournalEntry(
                new EntryId("E-5"),
                BOOKED_AT,
                "duplicate",
                List.of(
                    Posting.debit(DEBIT, Money.of("1.00", "EUR")),
                    Posting.credit(DEBIT, Money.of("1.00", "EUR")))));
    assertThrows(
        InvalidLedgerInputException.class,
        () -> new JournalEntry(new EntryId("E-6"), BOOKED_AT, "x".repeat(201), postings("1.00")));
    List<Posting> withNull = new ArrayList<>(postings("1.00"));
    withNull.add(null);
    assertThrows(
        InvalidLedgerInputException.class,
        () -> new JournalEntry(new EntryId("E-7"), BOOKED_AT, "null", withNull));
    assertThrows(
        NullPointerException.class,
        () -> new JournalEntry(null, BOOKED_AT, "null id", postings("1.00")));
  }

  @Test
  void rejectsMorePostingsThanTheLimit() {
    List<Posting> postings = new ArrayList<>();
    for (int i = 0; i < JournalEntry.MAX_POSTINGS + 1; i++) {
      postings.add(Posting.debit(new AccountId("acc-" + i), Money.of("1.00", "EUR")));
    }
    assertThrows(
        InvalidLedgerInputException.class,
        () -> new JournalEntry(new EntryId("E-8"), BOOKED_AT, "too many", postings));
  }

  @Test
  void validatesIdentifiersAndPostings() {
    assertEquals("acc-debit", DEBIT.value());
    assertEquals("acc-debit", DEBIT.toString());
    assertEquals(DEBIT, AccountId.of("acc-debit"));
    assertThrows(InvalidLedgerInputException.class, () -> new AccountId("-bad"));
    assertThrows(InvalidLedgerInputException.class, () -> new AccountId("a".repeat(65)));
    assertThrows(NullPointerException.class, () -> new AccountId(null));
    assertThrows(InvalidLedgerInputException.class, () -> new EntryId("bad id"));
    assertThrows(InvalidLedgerInputException.class, () -> new EntryId(""));
    assertEquals("E-1", EntryId.of("E-1").toString());
    assertEquals(0, EntryId.of("E-1").compareTo(new EntryId("E-1")));
    assertEquals(0, DEBIT.compareTo(new AccountId("acc-debit")));
    assertThrows(InvalidLedgerInputException.class, () -> Posting.debit(DEBIT, Money.zero(EUR)));
    assertThrows(InvalidLedgerInputException.class, () -> Posting.credit(DEBIT, Money.zero(EUR)));
    assertThrows(
        InvalidLedgerInputException.class,
        () -> new Posting(DEBIT, new Money(BigDecimal.ZERO, EUR)));
    assertThrows(NullPointerException.class, () -> new Posting(null, Money.of("1.00", "EUR")));
  }

  private static JournalEntry entry(String entryId, List<Posting> postings) {
    return new JournalEntry(new EntryId(entryId), BOOKED_AT, "generated", postings);
  }

  private static List<Posting> postings(String amount) {
    return List.of(
        Posting.debit(DEBIT, Money.of(amount, "EUR")),
        Posting.credit(CREDIT, Money.of(amount, "EUR")));
  }
}
