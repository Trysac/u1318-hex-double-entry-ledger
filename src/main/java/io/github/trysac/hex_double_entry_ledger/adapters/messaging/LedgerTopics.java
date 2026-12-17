package io.github.trysac.hex_double_entry_ledger.adapters.messaging;

/** Names of the Kafka topics of the ledger. */
public final class LedgerTopics {

  /** Topic carrying inbound posting commands. */
  public static final String COMMANDS = "ledger-commands";

  /** Topic carrying outbound domain events. */
  public static final String EVENTS = "ledger-events";

  private LedgerTopics() {}
}
