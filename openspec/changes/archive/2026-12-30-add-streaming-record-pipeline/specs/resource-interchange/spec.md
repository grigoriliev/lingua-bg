# Resource interchange

## ADDED Requirements

### Requirement: Optional streaming writer lookup
The Java registry SHALL expose typed lookup of writers that support output sessions using the same exact format identifier and record class as ordinary writer lookup. The existing writer registration SHALL accept both kinds of writer in the same slot. An iterable-only writer SHALL remain usable without being advertised as session capable.

#### Scenario: Existing writer lambda
- **WHEN** a client registers a two-argument iterable writer lambda
- **THEN** the ordinary lookup returns it, the streaming lookup is empty and neither lookup invokes the writer

#### Scenario: Session-capable writer
- **WHEN** a client registers a streaming writer through the existing writer registration
- **THEN** both lookups return the same writer for its exact typed key
- **AND** attempting to register another writer of either kind for that key still fails without changing the existing registration

#### Scenario: Missing support
- **WHEN** a streaming lookup requests an unknown identifier, a reader-only key or an existing identifier with a different record class
- **THEN** the result is empty without invoking any handler

#### Scenario: Discovery compatibility
- **WHEN** a client compares the built-in registry descriptors and the packaged `formats` listing after session support is enabled
- **THEN** CSV, text and TSV still advertise read and write support in the existing order with no extra direction, format or container entries

### Requirement: Iterable compatibility for streaming writers
A streaming writer SHALL also support the existing single-pass iterable operation. Each such call SHALL use one fresh session, preserve encounter order and duplicates, finish only on normal completion and close the session on every exit after opening.

#### Scenario: Single-use iterable
- **WHEN** an existing client passes a sequence that permits only one iterator to a streaming writer through ordinary writer lookup
- **THEN** one session accepts all values in order, finishes once and closes once without closing the caller's output

#### Scenario: Iterator fails
- **WHEN** the iterator throws after the first successful record
- **THEN** the original exception propagates, no finish occurs and session cleanup still runs
