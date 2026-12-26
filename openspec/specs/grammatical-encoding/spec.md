# grammatical-encoding Specification

## Purpose

Define the packed grammatical values shared by dictionary entries, BTB tags and saved files.

## Characterization baseline (2026-12-26)

[GrammarTest](../../../lingua-bg-core/src/test/java/eu/ideya/lingua/bg/core/GrammarTest.java) checks these literal UIDs independently of tag round trips. The rendered tag can differ from the input. Parsing each rendered tag with the same type recovers its UID.

| Type | Input | Decimal UID | Rendered |
| --- | --- | ---: | --- |
| 40 | `Ncfs` | 335544338 | `Ncfs--` |
| 76 | `Afs` | 637534226 | `Afs-` |
| 90 | `Ppe-os1` | 754975376 | `Pp--os1--` |
| 131 | `Mcms` | 1098907793 | `Mcms-` |
| 142 | `Vxitf-r1s` | 1191445648 | `Vxitf-r1s` |

For candidate `Nc` and requested features `Ncfp`, `differentTags` returns false because the shared positions agree. `hasFeatures` also returns false because the candidate lacks required positions.

[GrammarResourceTest](../../../lingua-bg-core/src/test/java/eu/ideya/lingua/bg/core/GrammarResourceTest.java) covers type 90 pronouns and verb headers 142 and 143. A missing tab or a lexical class mismatch at the start of a later group produces a diagnostic. The loader returns with the previous group intact and closes the stream.

### Known conversion defects

[KnownDefectTest](../../../lingua-bg-core/src/test/java/eu/ideya/lingua/bg/core/KnownDefectTest.java) records three asymmetric conversions. Types 190, 191 and 192 render as `I`, `T` and `R` respectively. The typed parser returns `-1` for each corresponding tag and type. These observations do not require future parsers to reject those tags.

## Requirements

### Requirement: Grammar type representation
Core SHALL encode type numbers 1 through 208 in bits 23–30 and the absent, a, b and c suffixes as 0 through 3 in bits 21–22 respectively.

#### Scenario: Boundary types
- **WHEN** a caller encodes 1 and 208c
- **THEN** the values are 0x00800000 and 0x68600000 respectively

#### Scenario: Out of range
- **WHEN** a caller encodes 0 or 209
- **THEN** each result is -1

### Requirement: Typed noun labels
Core SHALL preserve the supplied noun type and independent features when encoding a BTB noun tag or replacing its number.

#### Scenario: Feminine noun
- **WHEN** a caller encodes Ncfs with type 40
- **THEN** the UID is 335544338 and renders as Ncfs--

#### Scenario: Replace singular with plural
- **WHEN** the number in UID 335544338 changes to plural
- **THEN** the resulting UID is 335544354 and renders as Ncfp--

### Requirement: Typed BTB resource loading
Core SHALL read UTF-8 spelling and tag pairs separated by a tab, group rows into blank-separated lexemes and apply the active grammar type to the features decoded from each compatible tag. The first row in each group supplies its lemma. Core SHALL close the supplied stream.

#### Scenario: Pronoun with an inflected form
- **WHEN** a type 90 header precedes the rows `аз\tPpe-os1` and `мене\tPpelas1` where `\t` denotes a tab
- **THEN** мене resolves to аз and both entries carry type 90 with their respective pronoun features
- **AND** the stream is closed

#### Scenario: Inherited and replaced headers
- **WHEN** two verb groups follow header 142 with no intervening header and a third follows header 143
- **THEN** the first two lexemes retain type 142 and the third has type 143
- **AND** forms reference the first row of their own group in input order, including the final group terminated by end of stream

#### Scenario: Mismatched lexical class
- **WHEN** a complete pronoun group is followed by a new group beginning with a verb tag under the same pronoun header
- **THEN** the completed group remains, the incompatible row is absent and the stream is closed
