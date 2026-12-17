package io.github.trysac.hex_double_entry_ledger.application.port;

import io.github.trysac.hex_double_entry_ledger.domain.DomainEvent;
import java.util.List;

/** Outbound port: publishes domain events to the outside world. */
@FunctionalInterface
public interface DomainEventPublisher {

  /**
   * Publishes a batch of events, keeping their order.
   *
   * @param events the events to publish
   */
  void publish(List<DomainEvent> events);
}
