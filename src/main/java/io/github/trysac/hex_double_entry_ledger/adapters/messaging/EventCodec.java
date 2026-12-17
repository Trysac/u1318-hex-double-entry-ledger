package io.github.trysac.hex_double_entry_ledger.adapters.messaging;

import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.DomainEvent;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Reads and writes the JSON document carried by the {@code ledger-events} topic.
 *
 * <p>The wire format mirrors {@link CommandCodec} and keeps amounts as JSON numbers:
 *
 * <pre>{@code
 * {"type":"EntryPosted","entryId":"E-1","accountId":"acc-1","amount":100.00,
 *  "currency":"EUR","balanceAfter":100.00,"occurredAt":"2024-01-01T00:00:00Z"}
 * }</pre>
 */
public final class EventCodec {

  /** Stable code of the failures raised by this class. */
  public static final String INVALID_EVENT = "LEDGER_INVALID_EVENT";

  /** Type name of the only event of the ledger. */
  public static final String ENTRY_POSTED = "EntryPosted";

  private EventCodec() {}

  /**
   * Writes one event document.
   *
   * @param event the event to encode
   * @return the JSON text
   */
  public static String write(DomainEvent event) {
    Objects.requireNonNull(event, "event");
    Map<String, Object> root = new LinkedHashMap<>();
    root.put("type", ENTRY_POSTED);
    root.put("entryId", event.entryId().value());
    root.put("accountId", event.accountId().value());
    root.put("amount", event.amount().amount());
    root.put("currency", event.amount().currencyCode());
    root.put("balanceAfter", event.balanceAfter().amount());
    root.put("occurredAt", event.occurredAt().toString());
    return Json.write(root);
  }

  /**
   * Reads one event document.
   *
   * @param payload the JSON text
   * @return the event
   * @throws InvalidLedgerInputException when the document is malformed or of another type
   */
  public static DomainEvent read(String payload) {
    Map<String, Object> root = Json.parseObject(payload);
    String type = Json.requireString(root, "type");
    if (!ENTRY_POSTED.equals(type)) {
      throw error("unsupported event type '" + InvalidLedgerInputException.abbreviate(type) + "'");
    }
    Currency currency = Money.parseCurrency(Json.requireString(root, "currency"));
    return new DomainEvent.EntryPosted(
        new EntryId(Json.requireString(root, "entryId")),
        new AccountId(Json.requireString(root, "accountId")),
        new Money(Json.requireDecimal(root, "amount"), currency),
        new Money(Json.requireDecimal(root, "balanceAfter"), currency),
        parseInstant(Json.requireString(root, "occurredAt")));
  }

  private static Instant parseInstant(String text) {
    try {
      return Instant.parse(text);
    } catch (DateTimeParseException failure) {
      throw new InvalidLedgerInputException(
          INVALID_EVENT,
          "invalid timestamp '" + InvalidLedgerInputException.abbreviate(text) + "'",
          failure);
    }
  }

  private static InvalidLedgerInputException error(String message) {
    return new InvalidLedgerInputException(INVALID_EVENT, message);
  }
}
