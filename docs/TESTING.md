# Testing

## Running

```sh
mvn test                  # JUnit 5 and jqwik tests
make ci                   # the factory and CI gate
```

## Policy

- Domain tests use no Spring and no container.
- Application tests use hand-written fakes of `AccountRepository`, `JournalEntryRepository` and `DomainEventPublisher`.
- Adapter tests are integration tests and skip with a visible warning when Docker or the required service is missing.
- The supplied code excerpt contains production sources only; the test class names are therefore not listed here, to avoid inventing structure.
- Tests assert observable effects: returned values, thrown exceptions and their codes/messages.
- Tests are deterministic: no live model, no remote service, no wall clock and no test-order dependence.

## Tiers

- Local tier (`make ci`): domain tests, application tests with fakes, and the ArchUnit layer rules in `src/test` (`domain` free of frameworks, dependencies point inward, ports are interfaces, adapters are not called by domain or application).
- Property tier: jqwik properties over `1000` generated journals prove every accepted `JournalEntry` sums to `0` and each account balance equals the sum of its postings; a `100.00` against `99.99` entry is rejected with `UnbalancedEntryException`.
- Replay tier: a batch of `50` entries cut after entry `25` posts each entry exactly once, keyed by `entryId`.
- Conformance tier: the Spring Kafka adapter test uses Testcontainers, is tagged `conformance`, and skips without Docker. It covers consuming `ledger-commands` and producing `ledger-events` inside one Kafka transaction.

## Layout

Tests live in `src/test/java/`. The exact test class names are not part of the production code excerpt supplied for this documentation pass, so they are not listed here.
