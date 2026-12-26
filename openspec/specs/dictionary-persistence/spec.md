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

### Entry IDs after restoration

[PersistenceTest](../../../lingua-bg-core/src/test/java/eu/ideya/lingua/bg/core/PersistenceTest.java) uses separate writer and reader JVMs. After restoring книга and книги with IDs 1 and 2, the reader adds гора and гори with IDs 3 and 4 and checks all three indexes. Additional cases cover gaps, a higher existing counter and an empty snapshot.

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

### Requirement: Entry allocation after snapshot restoration

After a successful trusted snapshot restore, Core SHALL assign the next constructed entry one more than the highest ID previously allocated or restored by the same class, starting at 1 if none exist. This applies to sequential operations while the next ID fits in a signed 32-bit integer.

#### Scenario: Append a lexeme in a fresh JVM
- **GIVEN** a fresh JVM restores книга with ID 1 and its form книги with ID 2
- **WHEN** the caller adds гора and its form гори in that order
- **THEN** гора receives ID 3 and гори receives ID 4
- **AND** spelling, grammatical UID and ID lookups agree on all four entries
- **AND** книги resolves to книга and гори resolves to гора, each as the only form in its respective lexeme

#### Scenario: Snapshot contains gaps
- **GIVEN** a fresh JVM restores entries with IDs 1 and 7 only
- **WHEN** the caller constructs an entry directly
- **THEN** its ID is 8

#### Scenario: Another dictionary has already allocated higher IDs
- **GIVEN** the highest ID allocated in the JVM is 12
- **WHEN** a caller restores a snapshot with maximum ID 2 and constructs another entry
- **THEN** its ID is 13

#### Scenario: Empty snapshot
- **GIVEN** the highest allocated ID is 5
- **WHEN** a caller restores an empty snapshot and constructs another entry
- **THEN** its ID is 6
