# stress-coverage Specification

## Purpose

Let curators measure supplied stress on eligible Bulgarian form occurrences and account for every excluded record.

## Requirements

### Requirement: Stress exclusions and review
For each nonblank single token Audit SHALL use Core's Bulgarian stress analysis. Exclude standalone grave i as standaloneGraveI and any occurrence with malformed marks as malformed, once each, before checking form shape. An eligible occurrence with any marked positions SHALL count once as marked. Two or more positions also increment the multiple review count once. Preserve duplicates.

#### Scenario: Mixed valid and malformed evidence
- **WHEN** the lines are `а\u0301\u0300`, `к\u0301а\u0301`, `\u0301дом` and `пла́нина̀`
- **THEN** malformed is 3, eligible and marked are both 1, multiple is 1 and coverage is 1/1

#### Scenario: Standalone grave i
- **WHEN** the forms are `ѝ`, `и\u0300`, `Ѝ`, `И\u0300`, `и` and `мѝр`
- **THEN** standaloneGraveI is 4, marked and unmarked are both 1 and coverage is 1/2

### Requirement: Exact aggregate
Audit SHALL return one immutable Java summary of nonnegative 64-bit counts for the entire request. Records equal eligible plus headers, layout, phrases, standaloneGraveI, malformed and other. Eligible equals marked plus unmarked. Multiple is a subset of marked. Coverage SHALL be the unreduced pair marked/eligible, absent when eligible is zero. No rounding, averaging per input or implicit stress inference is permitted.

#### Scenario: Roadmap fixtures
- **WHEN** text A contains `кни́га`, `вода́`, `въ́лна`, `град`, `планина́`, `планина́` and dictionary B contains `5`, `книга/A`, `вода́`, `вълна́`, `град`, `река́`, one record per line
- **THEN** separate plain and selected ZIP runs yield A with 5/6 and B with 3/5 and one header
- **AND** one reviewed collection of A and B yields 2 payloads, 12 records, 1 header, 8 marked and 3 unmarked, with coverage 8/11

#### Scenario: Empty denominator
- **WHEN** an empty text file, a header-only dictionary or a payload containing only exclusions is counted
- **THEN** each succeeds with one payload, zero eligible, marked, unmarked and multiple, all applicable exclusion counts and absent coverage

### Requirement: Explicit stress command
On both launch paths Audit SHALL accept `stress --input FILE --format FORMAT [--member NAME]...` or `stress --collection FILE --root DIR` in the displayed order. Use the same semantics as Java. Success SHALL write one compact UTF-8 JSON object in the field order below followed by LF, with empty stderr and status 0. Use a fraction string or JSON null for coverage.

#### Scenario: Text A
- **WHEN** invoked with `stress --input A.zip --format text --member words.txt` on the roadmap fixture
- **THEN** the stdout line is `{"schemaVersion":1,"payloads":1,"records":6,"eligible":6,"marked":5,"unmarked":1,"multiple":0,"headers":0,"layout":0,"phrases":0,"standaloneGraveI":0,"malformed":0,"other":0,"coverage":"5/6"}`

#### Scenario: Bad arguments
- **WHEN** options are missing, misplaced, mixed, unknown or duplicated except for ordered members, or the caller supplies stdin, a URL, an empty member name or an unsupported format such as hunspell-aff
- **THEN** exit 2 before access with empty stdout and only `Usage: lingua-bg-audit stress (--input FILE --format FORMAT [--member NAME]... | --collection FILE --root DIR)` followed by LF on stderr

#### Scenario: Existing invocations
- **WHEN** the legacy option-first Turtle invocation processes the repeated six-label fixture without an audit list
- **THEN** only rdf.labels runs and still reports `bg: 5`
- **AND** existing unknown selections, top-level help, version and source operations retain their results, including inventory-only source verification

### Requirement: Complete success or safe failure
Audit SHALL withhold all totals until traversal, cleanup and required rechecks succeed. Java failures SHALL expose only a bounded code without sensitive causes or suppressed details. CLI operational failures SHALL exit 1 with empty stdout and only that code and LF on stderr. Preserve applicable source loading, review and digest codes. No paths, lexical evidence, record positions, scratch data or partial results may escape.

#### Scenario: Failure after a valid record
- **WHEN** a later selected payload has invalid UTF-8, an absent required count, a malformed entry or an oversized line
- **THEN** the operation fails with RECORD_FAILED and no totals

#### Scenario: Failure after a selected leaf
- **WHEN** the last archive checksum fails or skipped content exceeds traversal limits after a valid match
- **THEN** the operation fails with SELECTION_FAILED and no totals

#### Scenario: Unreadable file
- **WHEN** a direct file is absent or not a regular file
- **THEN** the operation fails with INPUT_IO

### Requirement: Projected summary units
For reviewed TSV Audit SHALL count one record per logical row including each filtered header. For reviewed XML count one record per selected string.

#### Scenario: Mixed projections
- **WHEN** a reviewed TSV has a header and two rows selecting `кни́га` and a reviewed XML payload selects `вода́` and `град` from one entry
- **THEN** Java and the collection command report 2 payloads, 5 records, 1 header, 4 eligible, 3 marked, 1 unmarked, no other exclusions, multiple 0 and coverage `3/4`
- **AND** the same result holds if the XML payload contains an additional entry with no selected strings

#### Scenario: Empty selections and empty strings
- **WHEN** one reviewed XML payload yields arrays `[]` and `["","бял дом","ѝ"]`
- **THEN** records is 3 with one layout, one phrase, one standaloneGraveI and absent coverage
- **AND** a valid document with no matching record elements alone yields one payload, zero records and absent coverage

#### Scenario: Header-only TSV
- **WHEN** a single payload contains only the requested valid header
- **THEN** records and headers are both 1 and coverage is absent

#### Scenario: Existing direct formats
- **WHEN** the stress command receives direct format `tsv` or `xml`
- **THEN** the existing usage failure applies before access
