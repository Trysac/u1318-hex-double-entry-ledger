package io.github.trysac.hex_double_entry_ledger.adapters.messaging;

import io.github.trysac.hex_double_entry_ledger.application.PostEntryCommand;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.JournalEntry;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Reads and writes the JSON document carried by the {@code ledger-commands} topic.
 *
 * <p>The wire format is deliberately flat and explicit:
 *
 * <pre>{@code
 * {"entryId":"E-1","bookedAt":"2024-01-01T00:00:00Z","description":"opening",
 *  "currency":"EUR","lines":[{"accountId":"acc-1","amount":100.00},
 *  {"accountId":"acc-2","amount":-100.00}]}
 * }</pre>
 */
public final class CommandCodec {

  /** Stable code of the failures raised by this class. */
  public static final String INVALID_COMMAND = "LEDGER_INVALID_COMMAND";

  private CommandCodec() {}

  /**
   * Reads one command document.
   *
   * @param payload the JSON text
   * @return the command, not yet validated as a balanced entry
   * @throws InvalidLedgerInputException when the document is malformed
   */
  public static PostEntryCommand read(String payload) {
    Map<String, Object> root = Json.parseObject(payload);
    EntryId entryId = new EntryId(Json.requireString(root, "entryId"));
    Instant bookedAt = parseInstant(Json.requireString(root, "bookedAt"));
    String description = Json.optionalString(root, "description", "");
    Currency currency = Money.parseCurrency(Json.requireString(root, "currency"));
    List<Object> elements = Json.requireArray(root, "lines");
    if (elements.size() < JournalEntry.MIN_POSTINGS
        || elements.size() > JournalEntry.MAX_POSTINGS) {
      throw error(
          "a command needs between "
              + JournalEntry.MIN_POSTINGS
              + " and "
              + JournalEntry.MAX_POSTINGS
              + " lines");
    }
    List<PostEntryCommand.Line> lines = new ArrayList<>(elements.size());
    for (Object element : elements) {
      Map<String, Object> node = Json.requireObject(element, "lines");
      lines.add(
          new PostEntryCommand.Line(
              new AccountId(Json.requireString(node, "accountId")),
              Json.requireDecimal(node, "amount")));
    }
    return new PostEntryCommand(entryId, bookedAt, description, currency, lines);
  }

  /**
   * Writes one command document.
   *
   * @param command the command to encode
   * @return the JSON text
   */
  public static String write(PostEntryCommand command) {
    Objects.requireNonNull(command, "command");
    Map<String, Object> root = new LinkedHashMap<>();
    root.put("entryId", command.entryId().value());
    root.put("bookedAt", command.bookedAt().toString());
    root.put("description", command.description());
    root.put("currency", command.currency().getCurrencyCode());
    List<Object> lines = new ArrayList<>(command.lines().size());
    for (PostEntryCommand.Line line : command.lines()) {
      Map<String, Object> node = new LinkedHashMap<>();
      node.put("accountId", line.accountId().value());
      node.put("amount", line.amount());
      lines.add(node);
    }
    root.put("lines", lines);
    return Json.write(root);
  }

  private static Instant parseInstant(String text) {
    try {
      return Instant.parse(text);
    } catch (DateTimeParseException failure) {
      throw new InvalidLedgerInputException(
          INVALID_COMMAND,
          "invalid timestamp '" + InvalidLedgerInputException.abbreviate(text) + "'",
          failure);
    }
  }

  private static InvalidLedgerInputException error(String message) {
    return new InvalidLedgerInputException(INVALID_COMMAND, message);
  }
}
