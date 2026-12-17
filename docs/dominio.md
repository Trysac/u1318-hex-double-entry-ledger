# Dominio

Domain model of `hex-double-entry-ledger`. The file keeps its Spanish name by convention; its content is English.

## Ubiquitous language

| Term | Meaning |
|---|---|
| Account | Aggregate root. One account, its postings and its balance, in exactly one currency. |
| AccountId | Value object. Bounded, escaping-free identifier (`[A-Za-z0-9][A-Za-z0-9._:-]*`, at most 64 characters). |
| EntryId | Value object. The idempotency key of a journal entry. |
| Money | Value object. `BigDecimal` amount with scale `2` and `HALF_EVEN` rounding, plus a `java.util.Currency`. |
| Posting | Value object. One leg of an entry: an account and a signed amount, positive for a debit. |
| JournalEntry | Value object. An immutable, always balanced entry: one currency, distinct accounts, postings that sum to zero. |
| Ledger | The book of accounts and entries. It never converts between currencies. |
| Domain event | A fact that happened: currently `EntryPosted`. |

## Aggregates and invariants

### Account

* Accepts postings in one currency only; any other currency raises `CurrencyMismatchException`.
* `post(JournalEntry)` refuses an entry that does not touch the account (`InvalidLedgerInputException`).
* The balance always equals the sum of the stored postings; `restore(...)` recomputes it from them.
* Each accepted posting records one `DomainEvent.EntryPosted`, drained with `pullEvents()`.
* Instances are mutable and not thread-safe: load, mutate and save inside one transaction.

### JournalEntry

* Between `2` and `100` postings, on distinct accounts.
* All postings share one currency; mixing two raises `CurrencyMismatchException`.
* The postings sum to `0`; otherwise construction fails with `UnbalancedEntryException` carrying the difference.
* Description capped at `200` characters.

### Money

* Scale is always `2`; inputs with more decimals are rounded with `HALF_EVEN`.
* Input scale is capped at `18` and the absolute value at `1000000000000.00`, so a hostile payload cannot force unbounded work.
* `plus`, `minus` and `compareTo` across currencies raise `CurrencyMismatchException`.

## Use cases

* `PostEntry` posts a command once, keyed by `EntryId`. A replay returns `ALREADY_POSTED` and changes nothing. `handleAll` posts a batch in order, so a batch of `50` cut after entry `25` can be replayed safely.
* `GetBalance` returns the balance of an account, which is by construction the sum of its postings.

## Ports

`application.port` holds interfaces only: `AccountRepository`, `JournalEntryRepository`, `DomainEventPublisher`. Adapters implement them; the core never imports an adapter.

## Adapters

| Adapter | Role |
|---|---|
| `adapters.persistence.InMemoryLedgerStore` | Reference implementation of both repositories. Both maps are bounded and evict the oldest inserted key. |
| `adapters.messaging.KafkaDomainEventPublisher` | Publishes `ledger-events` with the entry id as key. |
| `adapters.messaging.LedgerCommandListener` | Consumes `ledger-commands` inside a Kafka transaction. |

## Context map

```
            ledger-commands (JSON)
                     |
                     v
  +---------------- Kafka adapter ----------------+
  |  LedgerCommandListener -> CommandCodec -> PostEntry
  |                                            |
  |                                   AccountRepository / JournalEntryRepository
  |                                            |
  |                                     InMemoryLedgerStore
  |                                            |
  |  KafkaDomainEventPublisher <- DomainEventPublisher <- Account (events)
  +------------------------------------------------+
                     |
                     v
            ledger-events (JSON)
```

## Design decisions not recorded as separate ADRs

* **Transport.** The wire format is JSON, read and written by a strict in-repository codec (`adapters.messaging.Json`) instead of an extra dependency. Documents are capped at 65536 characters and 8 nested containers, and duplicate keys are rejected.
* **Transactional listener.** `LedgerKafkaConfiguration` declares a `KafkaTransactionManager` as the only `PlatformTransactionManager`, and `LedgerCommandListener.onCommand` is `@Transactional`; every event produced through the same transactional template joins that transaction. Binding consumer offsets to the same transaction is the host container's job: it must create its `ConcurrentKafkaListenerContainerFactory` with that transaction manager.
* **Events after persistence.** `PostEntry` stores the entry and the accounts before publishing, so a failed publish leaves a consistent book that can be replayed by entry id.
* **Default persistence.** The in-memory store is the default adapter; a persistent adapter replaces it by declaring a bean of the same ports.
* **No credentials.** Settings come from `ledger.bootstrap-servers`, `ledger.consumer-group` and `ledger.transaction-id-prefix`; no secret is ever read, logged or written by the library.
