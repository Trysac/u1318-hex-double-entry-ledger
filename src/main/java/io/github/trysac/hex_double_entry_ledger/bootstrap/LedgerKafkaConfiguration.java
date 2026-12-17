package io.github.trysac.hex_double_entry_ledger.bootstrap;

import io.github.trysac.hex_double_entry_ledger.adapters.messaging.KafkaDomainEventPublisher;
import io.github.trysac.hex_double_entry_ledger.adapters.messaging.LedgerCommandListener;
import io.github.trysac.hex_double_entry_ledger.adapters.messaging.LedgerTopics;
import io.github.trysac.hex_double_entry_ledger.adapters.persistence.InMemoryLedgerStore;
import io.github.trysac.hex_double_entry_ledger.application.GetBalance;
import io.github.trysac.hex_double_entry_ledger.application.PostEntry;
import io.github.trysac.hex_double_entry_ledger.application.port.DomainEventPublisher;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.transaction.KafkaTransactionManager;

/**
 * Wiring of the hexagon: the use cases, the default adapters and the Kafka infrastructure.
 *
 * <p>The bean names are part of the integration contract; settings come from the {@code ledger.*}
 * properties and default to a local broker without any credential. The transaction manager bean is
 * the only {@code PlatformTransactionManager} of the context, so the {@code @Transactional}
 * listener binds to it. The listener container must be created by the host application with the
 * same transaction manager, which keeps consumer offsets and produced events in one Kafka
 * transaction.
 */
@Configuration
@EnableKafka
public class LedgerKafkaConfiguration {

  /** Creates the configuration. */
  public LedgerKafkaConfiguration() {}

  /**
   * Reads the settings of the adapter from the environment.
   *
   * @param bootstrapServers Kafka bootstrap servers
   * @param consumerGroup consumer group of the command listener
   * @param transactionIdPrefix prefix of the transactional producer identifiers
   * @return the settings
   */
  @Bean
  public Settings ledgerSettings(
      @Value("${ledger.bootstrap-servers:localhost:9092}") String bootstrapServers,
      @Value("${ledger.consumer-group:ledger}") String consumerGroup,
      @Value("${ledger.transaction-id-prefix:ledger-tx-}") String transactionIdPrefix) {
    return new Settings(bootstrapServers, consumerGroup, transactionIdPrefix);
  }

  /**
   * Creates the transactional producer factory.
   *
   * @param settings the adapter settings
   * @return the producer factory
   */
  @Bean
  public ProducerFactory<String, String> ledgerProducerFactory(Settings settings) {
    DefaultKafkaProducerFactory<String, String> factory =
        new DefaultKafkaProducerFactory<>(settings.producerConfigs());
    factory.setTransactionIdPrefix(settings.transactionIdPrefix());
    return factory;
  }

  /**
   * Creates the Kafka template used to publish events.
   *
   * @param producerFactory the transactional producer factory
   * @return the template
   */
  @Bean
  public KafkaTemplate<String, String> ledgerKafkaTemplate(
      ProducerFactory<String, String> producerFactory) {
    return new KafkaTemplate<>(producerFactory);
  }

  /**
   * Creates the Kafka transaction manager of the ledger.
   *
   * @param producerFactory the transactional producer factory
   * @return the transaction manager
   */
  @Bean
  public KafkaTransactionManager<String, String> ledgerKafkaTransactionManager(
      ProducerFactory<String, String> producerFactory) {
    return new KafkaTransactionManager<>(producerFactory);
  }

  /**
   * Creates the consumer factory of the command listener.
   *
   * @param settings the adapter settings
   * @return the consumer factory
   */
  @Bean
  public ConsumerFactory<String, String> ledgerConsumerFactory(Settings settings) {
    return new DefaultKafkaConsumerFactory<>(settings.consumerConfigs());
  }

  /**
   * Creates the event publisher adapter.
   *
   * @param template the transactional Kafka template
   * @return the publisher
   */
  @Bean
  public DomainEventPublisher ledgerEventPublisher(KafkaTemplate<String, String> template) {
    return new KafkaDomainEventPublisher(template, LedgerTopics.EVENTS);
  }

  /**
   * Creates the default in-memory store, which implements both persistence ports.
   *
   * @return the store
   */
  @Bean
  public InMemoryLedgerStore ledgerStore() {
    return new InMemoryLedgerStore();
  }

  /**
   * Creates the posting use case.
   *
   * @param store the store, implementing both persistence ports
   * @param publisher the event publisher
   * @return the use case
   */
  @Bean
  public PostEntry postEntry(InMemoryLedgerStore store, DomainEventPublisher publisher) {
    return new PostEntry(store, store, publisher);
  }

  /**
   * Creates the balance use case.
   *
   * @param store the store
   * @return the use case
   */
  @Bean
  public GetBalance getBalance(InMemoryLedgerStore store) {
    return new GetBalance(store);
  }

  /**
   * Creates the command listener.
   *
   * @param postEntry the posting use case
   * @return the listener
   */
  @Bean
  public LedgerCommandListener ledgerCommandListener(PostEntry postEntry) {
    return new LedgerCommandListener(postEntry);
  }

  /**
   * Settings of the Kafka adapter.
   *
   * @param bootstrapServers Kafka bootstrap servers, never a credential
   * @param consumerGroup consumer group of the command listener
   * @param transactionIdPrefix prefix of the transactional producer identifiers
   */
  public record Settings(
      String bootstrapServers, String consumerGroup, String transactionIdPrefix) {

    /**
     * Creates the settings.
     *
     * @param bootstrapServers Kafka bootstrap servers
     * @param consumerGroup consumer group of the command listener
     * @param transactionIdPrefix prefix of the transactional producer identifiers
     */
    public Settings {
      Objects.requireNonNull(bootstrapServers, "bootstrapServers");
      Objects.requireNonNull(consumerGroup, "consumerGroup");
      Objects.requireNonNull(transactionIdPrefix, "transactionIdPrefix");
      if (bootstrapServers.isBlank() || consumerGroup.isBlank() || transactionIdPrefix.isBlank()) {
        throw new InvalidLedgerInputException(
            "LEDGER_KAFKA_SETTINGS", "Kafka settings must not be blank");
      }
    }

    /**
     * Returns the producer configuration.
     *
     * @return a fresh mutable map of Kafka producer properties
     */
    public Map<String, Object> producerConfigs() {
      Map<String, Object> configs = new LinkedHashMap<>();
      configs.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
      configs.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
      configs.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
      configs.put(ProducerConfig.ACKS_CONFIG, "all");
      configs.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, Boolean.TRUE);
      return configs;
    }

    /**
     * Returns the consumer configuration.
     *
     * @return a fresh mutable map of Kafka consumer properties
     */
    public Map<String, Object> consumerConfigs() {
      Map<String, Object> configs = new LinkedHashMap<>();
      configs.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
      configs.put(ConsumerConfig.GROUP_ID_CONFIG, consumerGroup);
      configs.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
      configs.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
      configs.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
      configs.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, Boolean.FALSE);
      configs.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
      return configs;
    }
  }
}
