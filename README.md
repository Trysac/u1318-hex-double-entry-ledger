# hex-double-entry-ledger

[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![CI](https://github.com/Trysac/u1318-hex-double-entry-ledger/actions/workflows/ci.yml/badge.svg)](https://github.com/Trysac/u1318-hex-double-entry-ledger/actions/workflows/ci.yml)

Double-entry ledger with DDD: Account aggregate, journal entries that always balance, and a Spring Kafka adapter with exactly-once transactions

## Problem

A ledger that applies half an entry or applies an entry twice no longer balances. This library keeps the double-entry invariant in the domain (`Account` and `JournalEntry`), makes posting idempotent by `EntryId`, and wires a Spring Kafka adapter so commands and events can share a Kafka transaction.

## Install

Maven coordinates `io.github.trysac:hex-double-entry-ledger`. Until it is published to Maven Central, build it from a release tag with `mvn install`, then declare:

```xml
<dependency>
  <groupId>io.github.trysac</groupId>
  <artifactId>hex-double-entry-ledger</artifactId>
  <version>0.1.0</version>
</dependency>
```

Requires Java 21. The runtime dependency outside the JDK is Spring Kafka; tests use ArchUnit and Testcontainers.

## Usage

The public classes are in `io.github.trysac.hex_double_entry_ledger` and its `domain`, `application`, `adapters` and `bootstrap` subpackages. With the imports for `InMemoryLedgerStore`, `PostEntry`, `PostEntryCommand`, `EntryId`, `AccountId` and `GetBalance`:

```java
var store = new InMemoryLedgerStore();
var postEntry = new PostEntry(store, store, events -> events.forEach(System.out::println));
postEntry.handle(new PostEntryCommand(
    EntryId.of("E-1"), Instant.parse("2024-01-01T00:00:00Z"), "opening", Currency.getInstance("EUR"),
    List.of(new PostEntryCommand.Line(AccountId.of("cash"), new BigDecimal("100.00")),
            new PostEntryCommand.Line(AccountId.of("revenue"), new BigDecimal("-100.00")))));
System.out.println(new GetBalance(store).handle(AccountId.of("cash")).amount());
```

`PostEntry.handle` returns `POSTED` the first time and `ALREADY_POSTED` when the same `EntryId` is seen again.

## Public API

- Domain: `Account` aggregate (`open`, `restore`, `post`, `balance`, `postings`, `pullEvents`), `JournalEntry` (balanced entry, `MIN_POSTINGS`/`MAX_POSTINGS`), `Money` (`BigDecimal`, scale 2, `HALF_EVEN`), `AccountId` (max 64 chars, regex `[A-Za-z0-9][A-Za-z0-9._:-]*`), `EntryId`, `Posting`, sealed `DomainEvent` (`EntryPosted`).
- Application: `PostEntry` (`MAX_BATCH_SIZE = 1000`, idempotent by `EntryId`, `handleAll`), `GetBalance`, `PostEntryCommand` and `PostEntryCommand.Line`, ports `AccountRepository`, `JournalEntryRepository`, `DomainEventPublisher`.
- Adapters: `InMemoryLedgerStore` (`DEFAULT_MAX_ENTRIES = 10_000`, evicts the oldest inserted key when full), `CommandCodec`, `EventCodec`, `Json` (`MAX_LENGTH = 65_536`, `MAX_DEPTH = 8`, duplicate keys rejected), `KafkaDomainEventPublisher` (`MAX_TOPIC_LENGTH = 249`), `LedgerCommandListener`, `LedgerTopics` (`ledger-commands`, `ledger-events`).
- Bootstrap: `LedgerKafkaConfiguration` with `ledger.bootstrap-servers` (default `localhost:9092`), `ledger.consumer-group` (default `ledger`) and `ledger.transaction-id-prefix` (default `ledger-tx-`); producer `acks=all` and idempotence, consumer `auto.offset.reset=earliest`, auto-commit off and `read_committed`.

Errors: `LedgerException` is the base for coded failures such as `InvalidLedgerInputException`, `UnbalancedEntryException` and `CurrencyMismatchException` (`LEDGER_CURRENCY_MISMATCH`). `BlankInputException` is an `IllegalArgumentException` with message `input is blank`. Null arguments throw `NullPointerException` where the code uses `Objects.requireNonNull`.

Limits and options: commands carry between `JournalEntry.MIN_POSTINGS` and `JournalEntry.MAX_POSTINGS` lines; batches are capped at `PostEntry.MAX_BATCH_SIZE`; JSON documents are capped at `Json.MAX_LENGTH` characters and `Json.MAX_DEPTH` nested containers; the in-memory store capacity is set with `new InMemoryLedgerStore(int maxEntries)`. Money is single-currency per entry and account; mixing currencies throws `CurrencyMismatchException`. Multi-currency conversion is not implemented.

## Documentation

- [Architecture](docs/ARCHITECTURE.md) and [decisions](docs/decisions/)
- [Testing](docs/TESTING.md) and [security](docs/SECURITY.md)
- [Project record](docs/PROJECT.md) and [stack](docs/STACK.md)
- [Changelog](CHANGELOG.md) and [contributing guide](CONTRIBUTING.md)

## How to verify

Run `make ci` from the repository root. It runs the same gate as the factory and CI, and it must pass before a pull request.

## License

[MIT](LICENSE) (c) 2026 Miguel Gomez
