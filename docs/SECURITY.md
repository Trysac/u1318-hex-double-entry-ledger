# Security notes

## Threat model

`io.github.trysac:hex-double-entry-ledger` is a Java 21 library with a pure domain/application core and adapters for in-memory persistence and Spring Kafka. It does not authenticate, authorize, encrypt, or persist to durable storage.

Defended:

- Untrusted JSON: `Json` caps a document at `65_536` characters and `8` nested containers, rejects duplicate keys and trailing content, and raises `InvalidLedgerInputException` with code `LEDGER_INVALID_JSON`.
- Untrusted commands and events: `CommandCodec` and `EventCodec` require the named fields and types, cap command lines at `JournalEntry.MIN_POSTINGS`..`JournalEntry.MAX_POSTINGS`, reject unknown event types, and use `BigDecimal` for amounts.
- Identifiers and topics: `AccountId` is at most `64` characters and matches `[A-Za-z0-9][A-Za-z0-9._:-]*`; `KafkaDomainEventPublisher` rejects a blank topic or one longer than `249` characters.
- Currency mixing: an account and a journal entry are single-currency; `CurrencyMismatchException` (`LEDGER_CURRENCY_MISMATCH`) is thrown instead of converting.
- Bounded memory: `InMemoryLedgerStore` keeps at most `DEFAULT_MAX_ENTRIES` (`10_000`) accounts and entries by default, evicts the oldest inserted key when full, and rejects a non-positive capacity.
- Batch size: `PostEntry.handleAll` rejects more than `PostEntry.MAX_BATCH_SIZE` (`1000`) commands and rejects null commands.
- Idempotency: `PostEntry` checks `JournalEntryRepository.existsById(entryId)` before applying an entry and returns `ALREADY_POSTED` for a duplicate.
- Kafka transaction wiring: the library supplies a transactional `KafkaTemplate` and a `KafkaTransactionManager`; the `LedgerCommandListener` is `@Transactional` and publishes through the same producer factory. The producer uses `acks=all` and idempotence; the consumer uses `enable.auto.commit=false` and `read_committed`.

Not defended:

- Transport security and broker authentication: the defaults point at `localhost:9092` with no TLS, SASL, ACL or credential handling in the library.
- Authorization and tenant isolation: there is no notion of user, role or tenant.
- Durable storage and replay: the default `InMemoryLedgerStore` loses state on restart and evicts old entries at capacity, so `EntryId` idempotency is not durable beyond the store.
- End-to-end exactly-once: the listener container that binds consumer offsets to the Kafka transaction must be supplied by the host application; the library code does not configure that container.
- Encryption or redaction: descriptions, account IDs, amounts and balances are carried in JSON and events as plain text.
- Resource exhaustion above the fixed limits: a producer can still fill the bounded in-memory maps and cause eviction, and Kafka record size is not limited by this code.
- Multi-currency conversion, reporting, tax rules and a UI: these are out of scope.

## Publishing

Releases are git tags; publishing to Maven Central needs a namespace account and a signing key, which are never stored in the repository.

To report a vulnerability, see [SECURITY.md](../SECURITY.md).
