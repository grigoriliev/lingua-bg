# dictionary-persistence Specification

## Purpose

Describe how callers exchange ordered Bulgarian lexemes as text and restore trusted Core snapshots.

## Characterization baseline (2026-12-26)

[PersistenceTest](../../../lingua-bg-core/src/test/java/eu/ideya/lingua/bg/core/PersistenceTest.java) compares exported bytes with [local fixtures](../../../lingua-bg-core/src/test/resources/README.md). Text import assigns fresh IDs and rebuilds links. The reduced видя example retains three type 181 analyses in first-, second- and third-person order.

| Input after a complete lemma | Observed result |
| --- | --- |
| Form spelling without a UID line | Import prints a diagnostic and returns. |
| Form spelling followed by a nonnumeric UID | Import throws `NumberFormatException`. |

Both paths retain the completed lemma and close the supplied stream. Callers cannot assume an unsuccessful import leaves the dictionary unchanged.

The snapshot checks cover a trusted Core `b7b357c` fixture and a fresh round trip. They verify replacement across spelling, UID and ID indexes. Compatibility with older serialized class names remains unverified.

### Known ID collision after restoration

[KnownDefectTest](../../../lingua-bg-core/src/test/java/eu/ideya/lingua/bg/core/KnownDefectTest.java) uses separate writer and reader JVMs. Loading entries with IDs 1 and 2 before constructing any entries in the reader leaves the static counter at zero. The first new entry receives ID 1, colliding with the restored lemma. This is a risk for callers adding entries after restoration, outside the restoration guarantee below.

## Requirements

### Requirement: Full dictionary text export
Core SHALL write UTF-8 in entry ID order with an empty line before each lemma and LF-terminated spelling and decimal UID lines for each entry.

#### Scenario: One complete lexeme
- **WHEN** книга with UID 335544338 and its form книги with UID 335544354 are exported
- **THEN** the exact text with escaped line feeds is `\nкнига\n335544338\nкниги\n335544354\n`

#### Scenario: Empty dictionary
- **WHEN** an empty dictionary is exported
- **THEN** the file contains zero bytes

### Requirement: Full dictionary text import
Core SHALL append entries with newly assigned IDs, associate forms with the latest imported lemma, retain duplicates and close the supplied stream.

#### Scenario: Repeated form
- **GIVEN** a dictionary containing град
- **WHEN** a stream containing книга followed by two identical книги entries is imported
- **THEN** град remains and both new forms reference the new книга ID
- **AND** the dictionary has four entries and three spellings and the stream is closed

#### Scenario: A verb spelling has three analyses
- **GIVEN** a reduced lexeme with lemma видя (1518603920) and two forms spelled видя (1518866192 and 1518866320 in that order)
- **WHEN** the dictionary is exported as text and imported into an empty dictionary
- **THEN** the result has one spelling and three entries with the original lemma UID and ordered form UIDs
- **AND** both forms reference the imported lemma and form lookup returns it once

### Requirement: Trusted snapshot restoration
Core SHALL replace dictionary contents from a trusted snapshot of the current format, preserving IDs, lemma links, grammatical UIDs and order.

#### Scenario: Restore over existing contents
- **GIVEN** a snapshot of книга and its form книги
- **WHEN** the snapshot is loaded into a dictionary containing only град
- **THEN** град is absent and spelling, UID and ID lookups agree on the two restored entries
- **AND** книги resolves to the original lemma ID and appears in its lexeme
