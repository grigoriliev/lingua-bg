## ADDED Requirements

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
