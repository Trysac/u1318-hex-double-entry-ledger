package io.github.trysac.hex_double_entry_ledger.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_double_entry_ledger.adapters.messaging.LedgerTopics;
import io.github.trysac.hex_double_entry_ledger.adapters.persistence.InMemoryLedgerStore;
import io.github.trysac.hex_double_entry_ledger.application.GetBalance;
import io.github.trysac.hex_double_entry_ledger.application.PostEntry;
import io.github.trysac.hex_double_entry_ledger.application.PostEntryCommand;
import io.github.trysac.hex_double_entry_ledger.application.port.DomainEventPublisher;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.EntryId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.ProducerFactory;

class LedgerKafkaConfigurationTest {

  private static final Currency EUR = Currency.getInstance("EUR");
  private static final Instant BOOKED_AT = Instant.parse("2024-01-01T00:00:00Z");
  private static final AccountId DEBIT = new AccountId("acc-debit");
  private static final AccountId CREDIT = new AccountId("acc-credit");

  @Test
  void buildsTheKafkaInfrastructureWithoutConnecting() {
    LedgerKafkaConfiguration configuration = new LedgerKafkaConfiguration();
    LedgerKafkaConfiguration.Settings settings =
        configuration.ledgerSettings("broker:9092", "ledger-group", "ledger-tx-");
    ProducerFactory<String, String> producerFactory = configuration.ledgerProducerFactory(settings);

    assertNotNull(configuration.ledgerKafkaTemplate(producerFactory));
    assertNotNull(configuration.ledgerKafkaTransactionManager(producerFactory));
    ConsumerFactory<String, String> consumerFactory = configuration.ledgerConsumerFactory(settings);
    assertNotNull(consumerFactory);
    assertEquals(
        "broker:9092",
        producerFactory.getConfigurationProperties().get(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG));
    assertEquals(
        "ledger-group",
        consumerFactory.getConfigurationProperties().get(ConsumerConfig.GROUP_ID_CONFIG));
    assertEquals(
        "read_committed",
        consumerFactory.getConfigurationProperties().get(ConsumerConfig.ISOLATION_LEVEL_CONFIG));
  }

  @Test
  void wiresTheUseCasesOverTheInMemoryStore() {
    LedgerKafkaConfiguration configuration = new LedgerKafkaConfiguration();
    InMemoryLedgerStore store = configuration.ledgerStore();
    List<io.github.trysac.hex_double_entry_ledger.domain.DomainEvent> events = new ArrayList<>();
    DomainEventPublisher publisher = events::addAll;
    PostEntry postEntry = configuration.postEntry(store, publisher);
    GetBalance getBalance = configuration.getBalance(store);
    assertNotNull(configuration.ledgerCommandListener(postEntry));

    postEntry.handle(command("E-1"));

    assertEquals(1, store.entryCount());
    assertEquals(Money.of("100.00", "EUR"), getBalance.handle(DEBIT).amount());
    assertEquals(2, events.size());
  }

  @Test
  void settingsBuildProducerAndConsumerProperties() {
    LedgerKafkaConfiguration.Settings settings =
        new LedgerKafkaConfiguration.Settings("broker:9092", "ledger-group", "ledger-tx-");
    Map<String, Object> producer = settings.producerConfigs();
    Map<String, Object> consumer = settings.consumerConfigs();
    assertEquals("all", producer.get(ProducerConfig.ACKS_CONFIG));
    assertEquals("earliest", consumer.get(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG));
    assertEquals(Boolean.FALSE, consumer.get(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG));
    settings.producerConfigs().put("extra", "value");
    assertEquals(5, settings.producerConfigs().size());
    assertThrows(
        InvalidLedgerInputException.class,
        () -> new LedgerKafkaConfiguration.Settings(" ", "ledger-group", "ledger-tx-"));
    assertThrows(
        NullPointerException.class,
        () -> new LedgerKafkaConfiguration.Settings(null, "ledger-group", "ledger-tx-"));
    assertEquals("ledger-events", LedgerTopics.EVENTS);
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
}
