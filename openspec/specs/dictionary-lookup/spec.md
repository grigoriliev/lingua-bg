# Dictionary lookup

## Purpose

Describe how clients add Bulgarian words and resolve spellings to lemmas. Examples assume valid grammatical labels, each lemma created and added before its contiguous forms, and valid form references.

## Requirements

### Requirement: Entry identity and counts
The dictionary SHALL accept a lemma with lemma reference -1 and forms referencing its assigned ID. It SHALL count distinct spellings separately from stored entries.

#### Scenario: An inflected spelling with multiple analyses
- **GIVEN** a dictionary containing just the lemma книга
- **WHEN** two entries for книги with different grammatical labels are added under that lemma
- **THEN** the dictionary has two spellings and three entries
- **AND** the lexeme for книга contains both forms in entry ID order

### Requirement: Duplicate handling
Default insertion SHALL return null and leave stored counts unchanged for a repeated spelling, lemma reference and grammatical label. With duplicate checking disabled a newly constructed entry with the same values SHALL be accepted.

#### Scenario: Repeating a lemma
- **GIVEN** a dictionary with only the lemma книга
- **WHEN** the same lemma with the same label is added again using default checking
- **THEN** insertion returns null and there is still one stored entry

#### Scenario: Explicitly retaining a duplicate form
- **GIVEN** a stored form книги
- **WHEN** a new entry with the same spelling, lemma reference and label is inserted with checking disabled
- **THEN** the token count increases by one and the spelling count stays unchanged

### Requirement: Lemma resolution
Form lookup (findLemmas) SHALL match exact spelling, include matching lemmas themselves and return each resolved lemma ID once. Headword lookup (getLemmas) SHALL include only lemmas with that spelling. Both SHALL return empty arrays for absent spellings.

#### Scenario: Two analyses point to one headword
- **GIVEN** книги occurs only as two forms of книга
- **WHEN** the caller queries книги
- **THEN** form lookup returns книга once and headword lookup returns no entries

#### Scenario: A form is also a headword
- **GIVEN** a spelling occurs as a lemma and as a form of a different lemma
- **WHEN** the caller requests lemmas by form
- **THEN** both lemma IDs are returned

#### Scenario: Case differs
- **GIVEN** only lowercase книги is stored for that spelling
- **WHEN** the caller queries КНИГИ
- **THEN** both lookups return empty arrays

### Requirement: Optional tag filtering
A supplied tag SHALL filter the matching entries before resolving their lemma IDs. Only conflicting positions present in both tags and unequal to a hyphen on both sides SHALL exclude an entry.

#### Scenario: Partial tag
- **GIVEN** the sole entry for книги has tag Ncfp-- and references книга
- **WHEN** the caller requests lemmas with tag N-f
- **THEN** книга is returned

#### Scenario: Conflicting class
- **GIVEN** all entries for книги have noun tags beginning with N
- **WHEN** the caller requests lemmas with tag V
- **THEN** the result is empty
