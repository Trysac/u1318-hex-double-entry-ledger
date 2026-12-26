# Project record

## Objective

Double-entry ledger with DDD: Account aggregate, journal entries that always balance, and a Spring Kafka adapter with exactly-once transactions.

## Scope

- One Maven module under `io.github.trysac.hex_double_entry_ledger`, with the fixed hexagonal packages `domain`, `application`, `adapters` and `bootstrap`; dependencies point inward.
- Domain: `Account` aggregate, `Money`, `JournalEntry`, `AccountId`, `EntryId`, `Posting`, sealed `DomainEvent`, and the coded `LedgerException` family; `Money` uses `BigDecimal` scale 2 and `HALF_EVEN`.
- Application: `PostEntry` (idempotent by `EntryId`, batch limit 1000), `GetBalance`, `PostEntryCommand`, and the outbound ports `AccountRepository`, `JournalEntryRepository`, `DomainEventPublisher`.
- Adapters: bounded `InMemoryLedgerStore`, strict JSON `CommandCodec`/`EventCodec`/`Json`, Spring Kafka `KafkaDomainEventPublisher` and `LedgerCommandListener`, topics `ledger-commands` and `ledger-events`.
- Bootstrap: `LedgerKafkaConfiguration` wiring the use cases, adapters, transactional producer factory, `KafkaTransactionManager` and `ledger.*` settings.
- Tests required by the specification: ArchUnit layer rules, jqwik balance properties over 1000 generated journals, idempotent replay, currency mismatch, and a Testcontainers Kafka test tagged `conformance`.
- Documentation: this record, `docs/SECURITY.md`, `docs/TESTING.md`, `docs/dominio.md` and one ADR in `docs/decisions`.

## Timeline

| Date | Event |
|---|---|
| 2026 | Repository created from the factory utility template. |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric | Value |
|---|---|
| Tokens (input / output) | 3376382 / 338833 |
| Hours (human) | pending measurement |
| Cost (USD) | 1.8694 |

## Factory run u1318 (measured from API usage)

| Date (UTC) | Phase | Model | Batch | Input | Output | Cache write | Cache read | Cost (USD) |
|---|---|---|---|---|---|---|---|---|
| 2026-12-17 | generation | deepseek-v4.1-flash-1017 | yes | 6689 | 90771 | 0 | 0 | 0.1109 |
| 2026-12-17 | generation | deepseek-v4.1-flash-1017 | yes | 6463 | 53179 | 0 | 0 | 0.0658 |
| 2026-12-17 | generation | deepseek-v4.1-flash-1017 | yes | 6725 | 117585 | 0 | 0 | 0.1431 |
| 2026-12-17 | fix-1 | glm-5.3 | no | 108464 | 9270 | 0 | 741568 | 0.3854 |
| 2026-12-17 | fix-2 | glm-5.3 | no | 143478 | 14155 | 0 | 165184 | 0.3061 |
| 2026-12-17 | fix-3 | glm-5.3 | no | 226355 | 24469 | 0 | 575168 | 0.5741 |
| 2026-12-17 | fix-4 | glm-5.3 | no | 66246 | 3034 | 0 | 195136 | 0.1568 |
| 2026-12-17 | audit | deepseek-v4.1-flash-1017 | no | 279314 | 11650 | 0 | 833408 | 0.1028 |
| 2026-12-17 | docs | deepseek-v4.1-flash-1017 | no | 22184 | 14720 | 0 | 0 | 0.0243 |

Total: $1.8694. Prices: huawei line, as measured by its adapter. Providers serve the current version of each model id, so the date tells which version answered; versions, launch stages and price sources per line are in the factory's model register (docs/MODELS.md).

### Run summary

| Field | Value |
|---|---|
| Configuration | config-3 |
| Generation model | deepseek-v4.1-flash-1017 |
| Generation effort | high |
| Fix rounds | 0 |
| Elapsed (queue to ready) | 856.4 min |

| Round | Gate results |
|---|---|
| 0 | format ok, lint failed, format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit ok, osv ok |
| 1 | format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit failed |
| 2 | format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit failed |
| 3 | format ok, lint ok, semgrep ok, tests failed |
| 4 | format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit failed |
| 5 | run by hand on 2026-12-26, on Linux: every gate ok |
