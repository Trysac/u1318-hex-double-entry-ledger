package io.github.trysac.hex_double_entry_ledger.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_double_entry_ledger.adapters.messaging.EventCodec;
import io.github.trysac.hex_double_entry_ledger.adapters.messaging.KafkaDomainEventPublisher;
import io.github.trysac.hex_double_entry_ledger.adapters.messaging.LedgerTopics;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.DomainEvent;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Properties;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Conformance test: the adapter publishes a real event to a real broker.
 *
 * <p>Only CI runs it, and it skips with a visible warning when Docker is not available.
 */
@Tag("conformance")
@Testcontainers(disabledWithoutDocker = true)
class KafkaConformanceTest {

  @Container
  static final KafkaContainer KAFKA =
      new KafkaContainer(DockerImageName.parse("apache/kafka:3.8.1"));

  @Test
  void publishesAnEventToLedgerEvents() {
    LedgerKafkaConfiguration configuration = new LedgerKafkaConfiguration();
    LedgerKafkaConfiguration.Settings settings =
        configuration.ledgerSettings(
            KAFKA.getBootstrapServers(), "ledger-conformance", "ledger-conformance-tx-");
    ProducerFactory<String, String> producerFactory = configuration.ledgerProducerFactory(settings);
    KafkaTemplate<String, String> template = configuration.ledgerKafkaTemplate(producerFactory);
    KafkaDomainEventPublisher publisher =
        new KafkaDomainEventPublisher(template, LedgerTopics.EVENTS);
    DomainEvent event =
        new DomainEvent.EntryPosted(
            new EntryId("E-conformance"),
            new AccountId("acc-conformance"),
            Money.of("100.00", "EUR"),
            Money.of("100.00", "EUR"),
            Instant.parse("2024-01-01T00:00:00Z"));

    // The template is transactional, as in production where the listener's transaction wraps the
    // publish; run the publish inside a local Kafka transaction so it commits like it would there.
    template.executeInTransaction(
        operations -> {
          publisher.publish(List.of(event));
          return null;
        });

    Properties properties = new Properties();
    properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
    properties.put(ConsumerConfig.GROUP_ID_CONFIG, "ledger-conformance-" + entrySuffix());
    properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
    properties.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
    properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
    properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
    try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(properties)) {
      consumer.subscribe(List.of(LedgerTopics.EVENTS));
      ConsumerRecord<String, String> received = pollOne(consumer);
      assertNotNull(received);
      assertEquals("E-conformance", received.key());
      assertEquals(event, EventCodec.read(received.value()));
    }
    assertEquals(Currency.getInstance("EUR"), event.amount().currency());
    assertTrue(LedgerTopics.EVENTS.equals("ledger-events"));
  }

  private static ConsumerRecord<String, String> pollOne(KafkaConsumer<String, String> consumer) {
    for (int attempt = 0; attempt < 60; attempt++) {
      ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
      for (ConsumerRecord<String, String> record : records) {
        return record;
      }
    }
    return null;
  }

  private static String entrySuffix() {
    return Long.toHexString(System.nanoTime());
  }
}
