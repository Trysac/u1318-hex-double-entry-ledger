package io.github.trysac.hex_double_entry_ledger.adapters.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_double_entry_ledger.application.PostEntryCommand;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.DomainEvent;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import org.junit.jupiter.api.Test;

class MessagesTest {

  private static final Currency EUR = Currency.getInstance("EUR");
  private static final Instant BOOKED_AT = Instant.parse("2024-01-01T00:00:00Z");
  private static final AccountId DEBIT = new AccountId("acc-debit");
  private static final AccountId CREDIT = new AccountId("acc-credit");

  @Test
  void readsTheCommandWireFormat() {
    String payload =
        "{\"entryId\":\"E-1\",\"bookedAt\":\"2024-01-01T00:00:00Z\",\"description\":\"opening\","
            + "\"currency\":\"EUR\",\"lines\":[{\"accountId\":\"acc-debit\",\"amount\":100.00},"
            + "{\"accountId\":\"acc-credit\",\"amount\":-100.00}]}";
    PostEntryCommand command = CommandCodec.read(payload);
    assertEquals(new EntryId("E-1"), command.entryId());
    assertEquals(BOOKED_AT, command.bookedAt());
    assertEquals("opening", command.description());
    assertEquals(EUR, command.currency());
    assertEquals(2, command.lines().size());
    assertEquals("acc-debit", command.lines().get(0).accountId().value());
    assertEquals(new BigDecimal("100.00"), command.lines().get(0).amount());
    assertEquals(Money.of("100.00", "EUR"), command.toJournalEntry().amountFor(DEBIT));
  }

  @Test
  void roundTripsACommand() {
    PostEntryCommand command = command("E-2");
    PostEntryCommand read = CommandCodec.read(CommandCodec.write(command));
    assertEquals(command, read);
  }

  @Test
  void rejectsMalformedCommands() {
    assertThrows(InvalidLedgerInputException.class, () -> CommandCodec.read("{}"));
    assertThrows(InvalidLedgerInputException.class, () -> CommandCodec.read("not json"));
    assertThrows(
        InvalidLedgerInputException.class, () -> CommandCodec.read("{\"entryId\":\"E-1\"}"));
    assertThrows(
        InvalidLedgerInputException.class,
        () -> CommandCodec.read(commandWithTimestamp("yesterday")));
    assertThrows(
        InvalidLedgerInputException.class, () -> CommandCodec.read(commandWithLines("[]")));
    assertThrows(
        InvalidLedgerInputException.class,
        () -> CommandCodec.read(commandWithLines("[{\"accountId\":\"a\"}]")));
    assertThrows(NullPointerException.class, () -> CommandCodec.write(null));
  }

  @Test
  void roundTripsAnEvent() {
    DomainEvent event =
        new DomainEvent.EntryPosted(
            new EntryId("E-3"),
            DEBIT,
            Money.of("100.00", "EUR"),
            Money.of("100.00", "EUR"),
            BOOKED_AT);
    DomainEvent read = EventCodec.read(EventCodec.write(event));
    assertEquals(event, read);
    assertEquals("EntryPosted", EventCodec.ENTRY_POSTED);
  }

  @Test
  void rejectsMalformedEvents() {
    String valid =
        "{\"type\":\"EntryPosted\",\"entryId\":\"E-3\",\"accountId\":\"acc-debit\","
            + "\"amount\":100.00,\"currency\":\"EUR\",\"balanceAfter\":100.00,"
            + "\"occurredAt\":\"2024-01-01T00:00:00Z\"}";
    assertEquals(DEBIT, EventCodec.read(valid).accountId());
    assertThrows(
        InvalidLedgerInputException.class,
        () -> EventCodec.read(valid.replace("EntryPosted", "SomethingElse")));
    assertThrows(
        InvalidLedgerInputException.class,
        () -> EventCodec.read(valid.replace("2024-01-01T00:00:00Z", "yesterday")));
    assertThrows(
        InvalidLedgerInputException.class, () -> EventCodec.read(valid.replace("EUR", "EURO")));
    assertThrows(NullPointerException.class, () -> EventCodec.write(null));
  }

  private static PostEntryCommand command(String entryId) {
    return new PostEntryCommand(
        new EntryId(entryId),
        BOOKED_AT,
        "generated",
        EUR,
        List.of(
            new PostEntryCommand.Line(DEBIT, new BigDecimal("100.00")),
            new PostEntryCommand.Line(CREDIT, new BigDecimal("-100.00"))));
  }

  private static String commandWithTimestamp(String timestamp) {
    return "{\"entryId\":\"E-1\",\"bookedAt\":\""
        + timestamp
        + "\",\"currency\":\"EUR\",\"lines\":[{\"accountId\":\"a\",\"amount\":1},"
        + "{\"accountId\":\"b\",\"amount\":-1}]}";
  }

  private static String commandWithLines(String lines) {
    return "{\"entryId\":\"E-1\",\"bookedAt\":\"2024-01-01T00:00:00Z\",\"currency\":\"EUR\","
        + "\"lines\":"
        + lines
        + "}";
  }
}
