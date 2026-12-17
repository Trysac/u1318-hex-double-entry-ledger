package io.github.trysac.hex_double_entry_ledger.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_double_entry_ledger.application.port.AccountRepository;
import io.github.trysac.hex_double_entry_ledger.application.port.JournalEntryRepository;
import io.github.trysac.hex_double_entry_ledger.domain.Account;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.JournalEntry;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GetBalanceTest {

  private static final Currency EUR = Currency.getInstance("EUR");
  private static final Instant BOOKED_AT = Instant.parse("2024-01-01T00:00:00Z");
  private static final AccountId DEBIT = new AccountId("acc-debit");
  private static final AccountId CREDIT = new AccountId("acc-credit");

  @Test
  void returnsTheBalanceOfAnExistingAccount() {
    FakeAccounts accounts = new FakeAccounts();
    PostEntry postEntry = new PostEntry(accounts, new FakeEntries(), events -> {});
    GetBalance getBalance = new GetBalance(accounts);
    postEntry.handle(command("E-1", "100.00"));
    postEntry.handle(command("E-2", "50.00"));

    GetBalance.Balance balance = getBalance.handle(DEBIT);

    assertEquals(DEBIT, balance.accountId());
    assertEquals(EUR, balance.currency());
    assertEquals(Money.of("150.00", "EUR"), balance.amount());
    assertEquals(2, balance.postings());
  }

  @Test
  void rejectsUnknownAccountsAndNullIdentifiers() {
    GetBalance getBalance = new GetBalance(new FakeAccounts());
    InvalidLedgerInputException error =
        assertThrows(InvalidLedgerInputException.class, () -> getBalance.handle(DEBIT));
    assertEquals("LEDGER_ACCOUNT_NOT_FOUND", error.code());
    assertThrows(NullPointerException.class, () -> getBalance.handle(null));
    assertThrows(NullPointerException.class, () -> new GetBalance(null));
  }

  @Test
  void rejectsNegativePostingCounts() {
    assertThrows(
        InvalidLedgerInputException.class,
        () -> new GetBalance.Balance(DEBIT, EUR, Money.zero(EUR), -1));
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
