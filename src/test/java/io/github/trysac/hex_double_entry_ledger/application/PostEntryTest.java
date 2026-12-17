package io.github.trysac.hex_double_entry_ledger.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_double_entry_ledger.application.port.AccountRepository;
import io.github.trysac.hex_double_entry_ledger.application.port.JournalEntryRepository;
import io.github.trysac.hex_double_entry_ledger.domain.Account;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.DomainEvent;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.JournalEntry;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import io.github.trysac.hex_double_entry_ledger.domain.UnbalancedEntryException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PostEntryTest {

  private static final Currency EUR = Currency.getInstance("EUR");
  private static final Instant BOOKED_AT = Instant.parse("2024-01-01T00:00:00Z");
  private static final AccountId DEBIT = new AccountId("acc-debit");
  private static final AccountId CREDIT = new AccountId("acc-credit");

  @Test
  void postsAnEntryOnceAndPublishesOneEventPerLeg() {
    FakeAccounts accounts = new FakeAccounts();
    FakeEntries entries = new FakeEntries();
    List<DomainEvent> events = new ArrayList<>();
    PostEntry postEntry = new PostEntry(accounts, entries, events::addAll);

    PostEntry.Result result = postEntry.handle(command("E-1", "100.00"));

    assertEquals(PostEntry.Status.POSTED, result.status());
    assertEquals(new EntryId("E-1"), result.entryId());
    assertEquals(1, entries.findAll().size());
    assertEquals(Money.of("100.00", "EUR"), accounts.findById(DEBIT).orElseThrow().balance());
    assertEquals(Money.of("-100.00", "EUR"), accounts.findById(CREDIT).orElseThrow().balance());
    assertEquals(2, events.size());
  }

  @Test
  void replayingTheSameCommandChangesNothing() {
    FakeAccounts accounts = new FakeAccounts();
    FakeEntries entries = new FakeEntries();
    List<DomainEvent> events = new ArrayList<>();
    PostEntry postEntry = new PostEntry(accounts, entries, events::addAll);

    postEntry.handle(command("E-2", "10.00"));
    PostEntry.Result replay = postEntry.handle(command("E-2", "10.00"));

    assertEquals(PostEntry.Status.ALREADY_POSTED, replay.status());
    assertEquals(1, entries.findAll().size());
    assertEquals(Money.of("10.00", "EUR"), accounts.findById(DEBIT).orElseThrow().balance());
    assertEquals(2, events.size());
  }

  @Test
  void replayingABatchCutAfterEntry25PostsEachEntryExactlyOnce() {
    FakeAccounts accounts = new FakeAccounts();
    FakeEntries entries = new FakeEntries();
    List<DomainEvent> events = new ArrayList<>();
    PostEntry postEntry = new PostEntry(accounts, entries, events::addAll);
    List<PostEntryCommand> batch = batchOf50();

    List<PostEntry.Result> first = postEntry.handleAll(batch.subList(0, 25));
    assertEquals(25, first.size());
    assertEquals(25, entries.findAll().size());

    List<PostEntry.Result> replay = postEntry.handleAll(batch);
    assertEquals(50, replay.size());
    assertEquals(50, entries.findAll().size());
    assertEquals(
        25,
        replay.stream()
            .filter(result -> result.status() == PostEntry.Status.ALREADY_POSTED)
            .count());
    assertEquals(Money.of("500.00", "EUR"), accounts.findById(DEBIT).orElseThrow().balance());
    assertEquals(Money.of("-500.00", "EUR"), accounts.findById(CREDIT).orElseThrow().balance());
    assertEquals(100, events.size());
  }

  @Test
  void rejectsUnbalancedCommands() {
    PostEntry postEntry = new PostEntry(new FakeAccounts(), new FakeEntries(), events -> {});
    PostEntryCommand unbalanced =
        new PostEntryCommand(
            new EntryId("E-3"),
            BOOKED_AT,
            "unbalanced",
            EUR,
            List.of(
                new PostEntryCommand.Line(DEBIT, new BigDecimal("100.00")),
                new PostEntryCommand.Line(CREDIT, new BigDecimal("-99.99"))));
    assertThrows(UnbalancedEntryException.class, () -> postEntry.handle(unbalanced));
  }

  @Test
  void rejectsInvalidBatchesAndCommands() {
    PostEntry postEntry = new PostEntry(new FakeAccounts(), new FakeEntries(), events -> {});
    assertThrows(NullPointerException.class, () -> postEntry.handle(null));
    assertThrows(NullPointerException.class, () -> postEntry.handleAll(null));
    List<PostEntryCommand> withNull = new ArrayList<>();
    withNull.add(null);
    assertThrows(InvalidLedgerInputException.class, () -> postEntry.handleAll(withNull));
    assertThrows(
        InvalidLedgerInputException.class,
        () -> new PostEntryCommand(new EntryId("E-4"), BOOKED_AT, "", EUR, List.of()));
  }

  private static List<PostEntryCommand> batchOf50() {
    List<PostEntryCommand> commands = new ArrayList<>();
    for (int i = 1; i <= 50; i++) {
      commands.add(command("E-" + i, "10.00"));
    }
    return commands;
  }

  private static PostEntryCommand command(String entryId, String amount) {
    return new PostEntryCommand(
        new EntryId(entryId),
        BOOKED_AT,
        "generated",
        EUR,
        List.of(
            new PostEntryCommand.Line(DEBIT, new BigDecimal(amount)),
            new PostEntryCommand.Line(CREDIT, new BigDecimal(amount).negate())));
  }

  private static final class FakeAccounts implements AccountRepository {

    private final Map<AccountId, Account> accounts = new LinkedHashMap<>();

    @Override
    public Optional<Account> findById(AccountId accountId) {
      return Optional.ofNullable(accounts.get(accountId));
    }

    @Override
    public void save(Account account) {
      accounts.put(account.id(), account);
    }
  }

  private static final class FakeEntries implements JournalEntryRepository {

    private final Map<EntryId, JournalEntry> entries = new LinkedHashMap<>();

    @Override
    public boolean existsById(EntryId entryId) {
      return entries.containsKey(entryId);
    }

    @Override
    public Optional<JournalEntry> findById(EntryId entryId) {
      return Optional.ofNullable(entries.get(entryId));
    }

    @Override
    public void save(JournalEntry entry) {
      entries.put(entry.entryId(), entry);
    }

    @Override
    public List<JournalEntry> findAll() {
      return List.copyOf(entries.values());
    }
  }
}
