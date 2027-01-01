# Bulgarian stress analysis

## Purpose

Let Java callers compare Bulgarian spellings and inspect supplied stress
positions and malformed marks while preserving the original text.

## ADDED Requirements

### Requirement: Analysis of one spelling

Core SHALL expose an immutable analysis through its existing exported
package on Java 11. It SHALL preserve the exact input and return a comparison
spelling, ordered marked vowel positions, a standalone `ѝ` flag and
ordered malformed marks. It SHALL accept any non-null string as one spelling
without trimming, splitting or inferring stress.

#### Scenario: An unmarked spelling
- **WHEN** a caller analyzes `" град "` with both spaces
- **THEN** both strings retain both spaces, both lists are empty and the flag is false

#### Scenario: Empty input
- **WHEN** the input is the empty string
- **THEN** both strings are empty, both lists are empty and the flag is false

#### Scenario: Missing input
- **WHEN** a caller passes null
- **THEN** analysis throws `NullPointerException`

#### Scenario: Independent results
- **WHEN** a caller analyzes `кни́га` and then `град` on another thread
- **THEN** the first result still has positions `[1]` and the second has none
- **AND** neither result allows modifications to either list

### Requirement: Bulgarian vowel identification

Core SHALL group each non-mark code point with its following Unicode
marks in NFD. For vowel identification only, it SHALL ignore acute
and grave, recompose the group to NFC and count it once if its first
character is one of а е и о у ъ ю я or their capitals. Leading marks have
no base. Other letters, including й and ь, SHALL consume no position.

#### Scenario: Uppercase vowels and non-vowels
- **WHEN** a caller analyzes the synthetic string `АЕИОУЪЙЬЮЯ\u0301`
- **THEN** the comparison spelling is `АЕИОУЪЙЬЮЯ` with positions `[8]`

### Requirement: Comparison spelling and vowel positions

Core SHALL return case-sensitive NFC with only valid lexical stress marks
removed. For each Bulgarian vowel, the first combining acute (U+0301)
or grave (U+0300) on that vowel SHALL
contribute its one-based vowel number once in reading order, except for
standalone `ѝ`. Canonically equivalent inputs SHALL agree on all
derived fields.

#### Scenario: Two patterns for one spelling
- **WHEN** the inputs are `въ́лна`, `вълна́` and `вълна`
- **THEN** all three comparison spellings are `вълна`
- **AND** their positions are respectively `[1]`, `[2]` and `[]`

#### Scenario: Accent choice and case
- **WHEN** the inputs are `вода\u0301`, `вода\u0300` and `ВОДА\u0301`
- **THEN** every result has positions `[2]` and retains its exact original
- **AND** the comparison spellings are `вода`, `вода` and `ВОДА` respectively

#### Scenario: Breve preserves a consonant
- **WHEN** the inputs are `майка́` and `маи\u0306ка\u0301`
- **THEN** both give `майка` with positions `[2]` and no malformed marks

#### Scenario: Multiple vowels carry marks
- **WHEN** the input is `пла́нина̀`
- **THEN** the comparison spelling is `планина` with positions `[1, 3]` and no malformed marks

### Requirement: Standalone `ѝ`

Core SHALL set the standalone flag exactly when the entire input is
canonically equivalent to `ѝ` or `Ѝ`. For these inputs it SHALL retain the
grave in the comparison spelling and return both lists empty.

#### Scenario: Distinguish the two lowercase spellings
- **WHEN** a caller analyzes `и`, `ѝ` and `и\u0300`
- **THEN** the comparison spellings are `и`, `ѝ` and `ѝ`, and only the last two set the flag
- **AND** the last original still consists of two code points

#### Scenario: Capitals and embedded grave
- **WHEN** a caller analyzes `И\u0300` and `мѝр`
- **THEN** the first result has comparison spelling `Ѝ` and sets the flag
- **AND** the second gives `мир` with positions `[1]` and clears the flag

### Requirement: Malformed stress marks

Core SHALL retain every misplaced or repeated accent in the comparison
spelling and report each in order by accent code point, zero-based
code point index in NFD input and reason. An accent without a Bulgarian
vowel base is misplaced. Every accent after the first on the same vowel
is repeated. Neither contributes a position or suppresses valid evidence.

#### Scenario: Unattached accent and consonant accent
- **WHEN** the input is `\u0301к\u0300а\u0301`
- **THEN** the comparison spelling is `\u0301к\u0300а` with positions `[1]`
- **AND** misplaced U+0301 at index 0 and misplaced U+0300 at index 2 are reported

#### Scenario: Extra accents on one vowel
- **WHEN** the input is `а\u0301\u0301\u0300`
- **THEN** the comparison spelling is `а\u0301\u0300` with positions `[1]`
- **AND** repeated U+0301 at index 2 and repeated U+0300 at index 3 are reported

#### Scenario: A decomposed consonant follows a supplementary character
- **WHEN** the input is `😀й\u0301`
- **THEN** the comparison spelling remains `😀й\u0301` with no positions
- **AND** the misplaced acute has index 3 after the emoji, и and breve in NFD

### Requirement: Dictionary independence

Analysis SHALL require no dictionary, allocate no word entry IDs and
leave exact dictionary lookup unchanged.

#### Scenario: Comparison spelling remains opt-in
- **GIVEN** a dictionary containing only `книга` as a lemma with ID n
- **WHEN** the caller analyzes `кни́га` and constructs the next entry with no intervening allocations
- **THEN** the next ID is n + 1
- **AND** lemma lookup by the original returns nothing and lookup by the comparison spelling returns the stored lemma
