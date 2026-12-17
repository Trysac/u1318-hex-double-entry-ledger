package io.github.trysac.hex_double_entry_ledger.application;

import io.github.trysac.hex_double_entry_ledger.application.port.AccountRepository;
import io.github.trysac.hex_double_entry_ledger.application.port.DomainEventPublisher;
import io.github.trysac.hex_double_entry_ledger.application.port.JournalEntryRepository;
import io.github.trysac.hex_double_entry_ledger.domain.Account;
import io.github.trysac.hex_double_entry_ledger.domain.DomainEvent;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.JournalEntry;
import io.github.trysac.hex_double_entry_ledger.domain.Posting;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Use case: post one balanced journal entry exactly once.
 *
 * <p>Idempotency is keyed by {@link EntryId}: a command whose entry is already stored is answered
 * with {@link Status#ALREADY_POSTED} and changes nothing. Every posting is applied to a freshly
 * rehydrated aggregate, so a command that fails half way leaves the stored accounts untouched.
 */
public final class PostEntry {

  /** Largest accepted size of one batch. */
  public static final int MAX_BATCH_SIZE = 1000;

  private final AccountRepository accounts;
  private final JournalEntryRepository entries;
  private final DomainEventPublisher publisher;

  /**
   * Creates the use case.
   *
   * @param accounts outbound port for accounts
   * @param entries outbound port for journal entries
   * @param publisher outbound port for domain events
   */
  public PostEntry(
      AccountRepository accounts, JournalEntryRepository entries, DomainEventPublisher publisher) {
    this.accounts = Objects.requireNonNull(accounts, "accounts");
    this.entries = Objects.requireNonNull(entries, "entries");
    this.publisher = Objects.requireNonNull(publisher, "publisher");
  }

  /**
   * Posts one command.
   *
   * @param command the command to post
   * @return whether the entry was posted by this call
   */
  public Result handle(PostEntryCommand command) {
    Objects.requireNonNull(command, "command");
    if (entries.existsById(command.entryId())) {
      return new Result(command.entryId(), Status.ALREADY_POSTED);
    }
    JournalEntry entry = command.toJournalEntry();
    List<Account> touched = new ArrayList<>(entry.postings().size());
    for (Posting posting : entry.postings()) {
      Account account =
          accounts
              .findById(posting.accountId())
              .map(stored -> Account.restore(stored.id(), stored.currency(), stored.postings()))
              .orElseGet(() -> Account.open(posting.accountId(), entry.currency()));
      account.post(entry);
      touched.add(account);
    }
    entries.save(entry);
    accounts.saveAll(touched);
    List<DomainEvent> events = new ArrayList<>();
    for (Account account : touched) {
      events.addAll(account.pullEvents());
    }
    publisher.publish(events);
    return new Result(entry.entryId(), Status.POSTED);
  }

  /**
   * Posts a batch of commands in order.
   *
   * @param commands at most {@value #MAX_BATCH_SIZE} commands
   * @return one result per command, in the same order
   */
  public List<Result> handleAll(List<PostEntryCommand> commands) {
    Objects.requireNonNull(commands, "commands");
    if (commands.size() > MAX_BATCH_SIZE) {
      throw new InvalidLedgerInputException(
          "LEDGER_BATCH_SIZE", "a batch must not exceed " + MAX_BATCH_SIZE + " commands");
    }
    List<Result> results = new ArrayList<>(commands.size());
    for (PostEntryCommand command : commands) {
      if (command == null) {
        throw new InvalidLedgerInputException(
            "LEDGER_COMMAND_NULL", "a batch must not contain null commands");
      }
      results.add(handle(command));
    }
    return results;
  }

  /** Outcome of one {@link #handle(PostEntryCommand)} call. */
  public enum Status {

    /** The entry was posted by this call. */
    POSTED,

    /** The entry had already been posted, so this call changed nothing. */
    ALREADY_POSTED
  }

  /**
   * Result of one {@link #handle(PostEntryCommand)} call.
   *
   * @param entryId the idempotency key of the entry
   * @param status whether this call posted the entry
   */
  public record Result(EntryId entryId, Status status) {

    /**
     * Creates the result.
     *
     * @param entryId the idempotency key of the entry
     * @param status whether this call posted the entry
     */
    public Result {
      Objects.requireNonNull(entryId, "entryId");
      Objects.requireNonNull(status, "status");
    }
  }
}
