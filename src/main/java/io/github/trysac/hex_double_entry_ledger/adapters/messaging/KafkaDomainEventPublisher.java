package io.github.trysac.hex_double_entry_ledger.adapters.messaging;

import io.github.trysac.hex_double_entry_ledger.application.port.DomainEventPublisher;
import io.github.trysac.hex_double_entry_ledger.domain.DomainEvent;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.LedgerException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

/**
 * Outbound adapter that publishes domain events to a Kafka topic.
 *
 * <p>The entry identifier is used as the record key, so all events of one entry land on the same
 * partition and keep their order. Sends are not awaited: inside a Kafka transaction the futures
 * complete when the transaction commits, so blocking on them would deadlock. Failures that Kafka
 * reports synchronously are turned into a {@link LedgerException} so the surrounding transaction
 * rolls back; asynchronous failures abort it as well.
 */
public final class KafkaDomainEventPublisher implements DomainEventPublisher {

  /** Largest accepted length of a topic name. */
  public static final int MAX_TOPIC_LENGTH = 249;

  /** Stable code of the failures raised by this class. */
  public static final String PUBLISH_FAILED = "LEDGER_EVENT_PUBLISH_FAILED";

  private final KafkaTemplate<String, String> template;
  private final String topic;

  /**
   * Creates the publisher.
   *
   * @param template the template bound to the transactional producer factory
   * @param topic the topic to publish to
   */
  public KafkaDomainEventPublisher(KafkaTemplate<String, String> template, String topic) {
    this.template = Objects.requireNonNull(template, "template");
    this.topic = requireTopic(topic);
  }

  /**
   * Publishes a batch of events, keeping their order.
   *
   * @param events the events to publish
   * @throws LedgerException when Kafka rejects a record synchronously
   */
  @Override
  public void publish(List<DomainEvent> events) {
    Objects.requireNonNull(events, "events");
    List<CompletableFuture<SendResult<String, String>>> sends = new ArrayList<>(events.size());
    for (DomainEvent event : events) {
      sends.add(template.send(topic, event.entryId().value(), EventCodec.write(event)));
    }
    for (CompletableFuture<SendResult<String, String>> send : sends) {
      if (send.isCompletedExceptionally()) {
        throw new LedgerException(
            PUBLISH_FAILED, "kafka rejected a record for topic '" + topic + "'");
      }
    }
  }

  /**
   * Returns the topic this publisher writes to.
   *
   * @return the topic name
   */
  public String topic() {
    return topic;
  }

  private static String requireTopic(String topic) {
    Objects.requireNonNull(topic, "topic");
    if (topic.isBlank() || topic.length() > MAX_TOPIC_LENGTH) {
      throw new InvalidLedgerInputException(
          "LEDGER_TOPIC",
          "invalid topic name '" + InvalidLedgerInputException.abbreviate(topic) + "'");
    }
    return topic;
  }
}
