package io.github.trysac.hex_double_entry_ledger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_double_entry_ledger.adapters.persistence.InMemoryLedgerStore;
import io.github.trysac.hex_double_entry_ledger.application.GetBalance;
import io.github.trysac.hex_double_entry_ledger.application.PostEntry;
import io.github.trysac.hex_double_entry_ledger.application.PostEntryCommand;
import io.github.trysac.hex_double_entry_ledger.domain.Account;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.DomainEvent;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.JournalEntry;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import io.github.trysac.hex_double_entry_ledger.domain.Posting;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class LedgerPropertiesTest {

  private static final Currency EUR = Currency.getInstance("EUR");
  private static final Instant BOOKED_AT = Instant.parse("2024-01-01T00:00:00Z");

  @Property(tries = 1000)
  void everyAcceptedJournalSumsToZero(@ForAll("journals") JournalEntry entry) {
    Money total = Money.zero(entry.currency());
    for (Posting posting : entry.postings()) {
      total = total.plus(posting.amount());
    }
    assertEquals(0, total.amount().signum());
    assertTrue(entry.postings().size() >= JournalEntry.MIN_POSTINGS);
  }

  @Property(tries = 1000)
  void everyAccountBalanceEqualsTheSumOfItsPostings(@ForAll("batches") List<JournalEntry> batch) {
    InMemoryLedgerStore store = new InMemoryLedgerStore();
    List<DomainEvent> events = new ArrayList<>();
    PostEntry postEntry = new PostEntry(store, store, events::addAll);
    GetBalance getBalance = new GetBalance(store);

    List<PostEntryCommand> commands = new ArrayList<>(batch.size());
    for (JournalEntry entry : batch) {
      commands.add(toCommand(entry));
    }
    postEntry.handleAll(commands);

    assertEquals(batch.size(), store.entryCount());
    Set<AccountId> accounts = new LinkedHashSet<>();
    for (JournalEntry entry : batch) {
      for (Posting posting : entry.postings()) {
        accounts.add(posting.accountId());
      }
    }
    for (AccountId accountId : accounts) {
      BigDecimal expected = BigDecimal.ZERO.setScale(2);
      for (JournalEntry entry : batch) {
        expected = expected.add(entry.amountFor(accountId).amount());
      }
      Account account = store.findById(accountId).orElseThrow();
      assertEquals(0, expected.compareTo(account.balance().amount()));
      assertEquals(0, expected.compareTo(getBalance.handle(accountId).amount().amount()));
    }
  }

  @Provide
  Arbitrary<JournalEntry> journals() {
    return Arbitraries.integers()
        .between(2, 5)
        .flatMap(
            size ->
                Arbitraries.longs()
                    .between(-500_000L, 500_000L)
                    .list()
                    .ofSize(size - 1)
                    .map(LedgerPropertiesTest::journal));
  }

  @Provide
  Arbitrary<List<JournalEntry>> batches() {
    return Arbitraries.integers()
        .between(1, 4)
        .flatMap(size -> journals().list().ofSize(size).map(LedgerPropertiesTest::renumber));
  }

  private static JournalEntry journal(List<Long> cents) {
    int size = cents.size() + 1;
    long[] values = new long[size];
    long sum = 0;
    for (int i = 0; i < size - 1; i++) {
      long value = cents.get(i) == 0L ? 1L : cents.get(i);
      values[i] = value;
      sum += value;
    }
    long last = -sum;
    if (last == 0L) {
      // Shift the first leg and rebalance, never producing a zero amount on either leg.
      long delta = values[0] == -1L ? -1L : 1L;
      values[0] = values[0] + delta;
      last = -delta;
    }
    values[size - 1] = last;
    List<Posting> postings = new ArrayList<>(size);
    for (int i = 0; i < size; i++) {
      postings.add(
          new Posting(new AccountId("acc-" + i), new Money(BigDecimal.valueOf(values[i], 2), EUR)));
    }
    return new JournalEntry(new EntryId("E-0"), BOOKED_AT, "generated", postings);
  }

  private static List<JournalEntry> renumber(List<JournalEntry> entries) {
    List<JournalEntry> renamed = new ArrayList<>(entries.size());
    for (int i = 0; i < entries.size(); i++) {
      JournalEntry entry = entries.get(i);
      renamed.add(
          new JournalEntry(
              new EntryId("E-" + i), entry.bookedAt(), entry.description(), entry.postings()));
    }
    return renamed;
  }

  private static PostEntryCommand toCommand(JournalEntry entry) {
    List<PostEntryCommand.Line> lines = new ArrayList<>(entry.postings().size());
    for (Posting posting : entry.postings()) {
      lines.add(new PostEntryCommand.Line(posting.accountId(), posting.amount().amount()));
    }
    return new PostEntryCommand(
        entry.entryId(), entry.bookedAt(), entry.description(), entry.currency(), lines);
  }
}
