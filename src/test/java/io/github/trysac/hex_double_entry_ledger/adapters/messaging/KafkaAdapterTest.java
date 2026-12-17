package io.github.trysac.hex_double_entry_ledger.adapters.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_double_entry_ledger.adapters.persistence.InMemoryLedgerStore;
import io.github.trysac.hex_double_entry_ledger.application.PostEntry;
import io.github.trysac.hex_double_entry_ledger.application.PostEntryCommand;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.DomainEvent;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.LedgerException;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

class KafkaAdapterTest {

  private static final Currency EUR = Currency.getInstance("EUR");
  private static final Instant BOOKED_AT = Instant.parse("2024-01-01T00:00:00Z");
  private static final AccountId DEBIT = new AccountId("acc-debit");
  private static final AccountId CREDIT = new AccountId("acc-credit");

  @Test
  void publishesEveryEventWithTheEntryAsKey() {
    RecordingTemplate template = new RecordingTemplate(false);
    KafkaDomainEventPublisher publisher =
        new KafkaDomainEventPublisher(template, LedgerTopics.EVENTS);
    publisher.publish(events());
    assertEquals(2, template.sent.size());
    assertEquals(LedgerTopics.EVENTS, template.sent.get(0)[0]);
    assertEquals("E-1", template.sent.get(0)[1]);
    DomainEvent decoded = EventCodec.read(template.sent.get(0)[2]);
    assertEquals(DEBIT, decoded.accountId());
    assertEquals(LedgerTopics.EVENTS, publisher.topic());
  }

  @Test
  void surfacesSynchronousRejections() {
    KafkaDomainEventPublisher publisher =
        new KafkaDomainEventPublisher(new RecordingTemplate(true), LedgerTopics.EVENTS);
    LedgerException error = assertThrows(LedgerException.class, () -> publisher.publish(events()));
    assertEquals(KafkaDomainEventPublisher.PUBLISH_FAILED, error.code());
    assertThrows(NullPointerException.class, () -> publisher.publish(null));
  }

  @Test
  void validatesItsConstructor() {
    RecordingTemplate template = new RecordingTemplate(false);
    assertThrows(NullPointerException.class, () -> new KafkaDomainEventPublisher(null, "topic"));
    assertThrows(
        InvalidLedgerInputException.class, () -> new KafkaDomainEventPublisher(template, " "));
    assertThrows(
        InvalidLedgerInputException.class,
        () -> new KafkaDomainEventPublisher(template, "t".repeat(250)));
  }

  @Test
  void handlesACommandRecord() {
    InMemoryLedgerStore store = new InMemoryLedgerStore();
    PostEntry postEntry = new PostEntry(store, store, events -> {});
    LedgerCommandListener listener = new LedgerCommandListener(postEntry);

    listener.onCommand(CommandCodec.write(command("E-2")));

    assertEquals(1, store.entryCount());
    assertEquals(Money.of("100.00", "EUR"), store.findById(DEBIT).orElseThrow().balance());
    assertThrows(NullPointerException.class, () -> new LedgerCommandListener(null));
  }

  @Test
  void rejectsCommandsThatDoNotBalance() {
    InMemoryLedgerStore store = new InMemoryLedgerStore();
    LedgerCommandListener listener =
        new LedgerCommandListener(new PostEntry(store, store, events -> {}));
    String unbalanced =
        "{\"entryId\":\"E-3\",\"bookedAt\":\"2024-01-01T00:00:00Z\",\"currency\":\"EUR\","
            + "\"lines\":[{\"accountId\":\"acc-debit\",\"amount\":100.00},"
            + "{\"accountId\":\"acc-credit\",\"amount\":-99.99}]}";
    assertThrows(
        io.github.trysac.hex_double_entry_ledger.domain.UnbalancedEntryException.class,
        () -> listener.onCommand(unbalanced));
    assertEquals(0, store.entryCount());
  }

  @Test
  void topicsAreTheOnesTheAdapterUses() {
    assertEquals("ledger-commands", LedgerTopics.COMMANDS);
    assertEquals("ledger-events", LedgerTopics.EVENTS);
  }

  private static List<DomainEvent> events() {
    return List.of(
        new DomainEvent.EntryPosted(
            new EntryId("E-1"),
            DEBIT,
            Money.of("100.00", "EUR"),
            Money.of("100.00", "EUR"),
            BOOKED_AT),
        new DomainEvent.EntryPosted(
            new EntryId("E-1"),
            CREDIT,
            Money.of("-100.00", "EUR"),
            Money.of("-100.00", "EUR"),
            BOOKED_AT));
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

  private static final class RecordingTemplate extends KafkaTemplate<String, String> {

    private final List<String[]> sent = new ArrayList<>();
    private final boolean failing;

    private RecordingTemplate(boolean failing) {
      super(new DefaultKafkaProducerFactory<>(Map.of()));
      this.failing = failing;
    }

    @Override
    public CompletableFuture<SendResult<String, String>> send(
        String topic, String key, String data) {
      sent.add(new String[] {topic, key, data});
      CompletableFuture<SendResult<String, String>> future = new CompletableFuture<>();
      if (failing) {
        future.completeExceptionally(new IllegalStateException("rejected"));
      } else {
        future.complete(null);
      }
      return future;
    }
  }

  @Test
  void recordingTemplateKeepsThePayload() {
    RecordingTemplate template = new RecordingTemplate(false);
    KafkaDomainEventPublisher publisher =
        new KafkaDomainEventPublisher(template, LedgerTopics.EVENTS);
    publisher.publish(List.of(events().get(0)));
    assertTrue(template.sent.get(0)[2].contains("EntryPosted"));
  }
}
