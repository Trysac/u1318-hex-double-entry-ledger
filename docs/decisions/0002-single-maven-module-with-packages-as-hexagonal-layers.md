# Single Maven module with packages as hexagonal layers

Status: accepted (generated, pending human review)

## Context

The build file is fixed to one Maven module, yet the library must show a hexagonal architecture with a pure domain, application use cases, adapters and a bootstrap, and the layer rules must be machine-checked so reviewers can trust the layout.

## Decision

The four layers are top-level packages under `io.github.trysac.hex_double_entry_ledger`: `domain`, `application` (with the `application.port` subpackage for outbound ports), `adapters` (`persistence`, `messaging`) and `bootstrap`. Dependencies point inward only: the domain imports nothing but the JDK, the application imports the domain, adapters and bootstrap may import both. ArchUnit rules in `HexagonalArchitectureTest` fail the build when the domain touches Spring or Kafka, when the application touches an adapter, when a port is not an interface, or when an adapter depends on the bootstrap.

## Consequences

The layout is visible in the package tree and enforced in `make ci`, so an accidental framework import is caught in review. One module means the adapters share the same class path and the same dependency versions, which is acceptable for a reference library; a persistent adapter is added as another package implementing the same ports. Splitting into several Maven modules later would keep the same packages and only move the boundary into the build file.
