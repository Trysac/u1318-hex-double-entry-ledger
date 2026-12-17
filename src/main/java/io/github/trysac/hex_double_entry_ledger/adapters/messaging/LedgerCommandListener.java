package io.github.trysac.hex_double_entry_ledger.adapters.messaging;

import io.github.trysac.hex_double_entry_ledger.application.PostEntry;
import io.github.trysac.hex_double_entry_ledger.application.PostEntryCommand;
import java.util.Objects;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inbound adapter that consumes {@value LedgerTopics#COMMANDS} and posts the commands it carries.
 *
 * <p>The listener method runs inside a Spring transaction. The library declares a {@code
 * KafkaTransactionManager} bean as the only {@code PlatformTransactionManager}, so the events
 * produced through the same transactional {@code KafkaTemplate} join that transaction: a command is
 * either posted with all of its events committed or not posted at all. Binding the consumer offsets
 * to the same transaction is a container concern, documented in {@code docs/dominio.md}.
 */
public final class LedgerCommandListener {

  private final PostEntry postEntry;

  /**
   * Creates the listener.
   *
   * @param postEntry the use case that posts the commands
   */
  public LedgerCommandListener(PostEntry postEntry) {
    this.postEntry = Objects.requireNonNull(postEntry, "postEntry");
  }

  /**
   * Handles one command record.
   *
   * @param payload the JSON command carried by the record
   */
  @KafkaListener(topics = LedgerTopics.COMMANDS, groupId = "${ledger.consumer-group:ledger}")
  @Transactional
  public void onCommand(String payload) {
    PostEntryCommand command = CommandCodec.read(payload);
    postEntry.handle(command);
  }
}
