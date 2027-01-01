# audit-findings Specification

## Purpose

Give curators a reproducible local comparison summary and optional lexical findings with only the evidence authorized for that run.

## Requirements

### Requirement: Equivalent Java and command results
Audit SHALL expose a Java comparison operation returning immutable totals and a leading `compare` command on both launch paths. Accept `compare --a SIDE --b SIDE [--map ROLE=ROLE] --from A|B` followed optionally by `--findings jsonl|tsv --run DIR`. SIDE is `--input FILE --format text|hunspell-dic [--member NAME]... --language bg --role form|lemma` or `--collection FILE --root DIR`. Require the displayed order and local paths.

#### Scenario: Aggregate success
- **WHEN** running `compare --a --input A.zip --format text --member words.txt --language bg --role form --b --input B.zip --format hunspell-dic --member bg.dic --language bg --role form --from A` on the roadmap example
- **THEN** status is 0 with empty stderr, no files and one compact UTF-8 JSON line ending in LF
- **AND** fields in order are schemaVersion (1), from ("A"), a, b and decisions, where a and b each contain the stress command fields in order followed by keys and markedKeys
- **AND** decisions is `{"ABSENT":1,"UNMARKED_ONLY":1,"DISJOINT":1,"PARTIAL":0,"COVERED":1}` in that order and agrees with Java and both findings modes

#### Scenario: Usage error
- **WHEN** language is missing, options are out of order, unknown or repeated except members, or only one of findings and run is present
- **THEN** exit 2 before access with empty stdout and one fixed usage line on stderr without echoing arguments

#### Scenario: Existing callers
- **WHEN** running existing registry, mutable numeric metrics, source, stress, help, version and option-first Turtle examples
- **THEN** all retain their previous results including only rdf.labels and `bg: 5` for the repeated Turtle fixture

### Requirement: Deterministic traced JSON Lines
JSON Lines mode SHALL stream compact UTF-8 LF-terminated objects to `findings.jsonl` through Interchange. Emit one decision per marked origin key in ascending language, role and spelling order using Java string order. Each object SHALL carry schemaVersion 1, kind, from, language, role, spelling, decision and both sides' patterns sorted lexicographically by integer list, with counts and one link per occurrence in input traversal order.

#### Scenario: Duplicate support
- **WHEN** comparing the roadmap ZIP files from A
- **THEN** the four decision objects have spellings вода, вълна, книга and планина in order
- **AND** планина has one A pattern [3] with count 2 and two links to `планина́`, and an empty B pattern array
- **AND** книга has one B pattern [] with count 1
- **AND** repeated identical runs produce byte-identical findings

### Requirement: Trace identity and review
Each JSON link SHALL bind the observed candidate to side, one-based input ordinal, ordered container kinds and member positions, one-based logical record within payload and nullable subrecord. Resolve it through the report to whole-file SHA-256, mapping and policy versions. Flag multi-position patterns. After decisions emit separate review objects grouped by side and malformed candidate in that order, with Core mark reasons, indices, counts and links. Exclude these from decision totals.

#### Scenario: Positions include layout
- **WHEN** two matching archive members at positions 1 and 3 each contain a dictionary header, blank and marked word
- **THEN** the two links have respective member positions 1 and 3, record 3 and null subrecord even when both sides reuse an input ID

#### Scenario: Review without a valid match
- **WHEN** A contains `а́` and B contains only `а́̀`
- **THEN** the decision is ABSENT and a separate B review identifies the repeated mark at zero-based NFD code point index 2

### Requirement: Missing word list
TSV mode SHALL stream only ABSENT origin spellings to `findings.tsv` through Interchange. Write one UTF-8 field per LF-terminated row without a header for each distinct marked candidate after outer whitespace removal. Within comparison key order sort exact candidate strings in Java string order. Omit counts, traces, unmarked candidates and reviews.

#### Scenario: Missing in each direction
- **WHEN** running the roadmap example from A and separately from B
- **THEN** the files contain only `планина́` and only `река́` respectively, each once

#### Scenario: Distinct variants
- **WHEN** the origin has `въ́лна`, `вълна́`, `въ́лна` and the target has no eligible words
- **THEN** two rows represent one ABSENT decision
- **WHEN** the target adds unmarked `вълна`
- **THEN** the file is empty

### Requirement: Private two-source report
Findings runs SHALL write a separate version 1 Audit `report.json` with direction, mode, original roles and mapping, policy versions, ordered per-side input fingerprints and mapping identities, effective configuration hashes, exact aggregate summary and findings row count, byte length and SHA-256. Keep all lexical values and record links exclusively in the requested findings. Omit paths, member names and free text from reports and diagnostics.

#### Scenario: Repeated input identities
- **WHEN** the same file is selected on both sides under different pinned profiles
- **THEN** the report distinguishes the two mappings and their hashes despite equal file hashes
- **AND** the existing Interchange extraction report and source verification formats remain unchanged

### Requirement: Complete publication
Audit SHALL use a fresh run directory outside reviewed roots and preserve every existing destination. Publish success only after input rechecks, writer completion, cleanup and independent readback of both closed files. Require a final completion receipt binding both lengths and SHA-256 hashes. An incomplete or altered bundle SHALL fail recheck. On success the CLI emits the same summary as aggregate mode.

#### Scenario: Output failure
- **WHEN** the directory already exists or a write, finish, close, readback or receipt operation fails
- **THEN** Audit returns OUTPUT_IO with no valid new completion and leaves pre-existing contents unchanged

#### Scenario: Late input failure
- **WHEN** a selected payload ends in invalid UTF-8 or skipped archive content fails integrity checks
- **THEN** Audit returns RECORD_FAILED or SELECTION_FAILED respectively with no successful result or findings

#### Scenario: Private operational failure
- **WHEN** any comparison fails after valid command parsing
- **THEN** exit 1 with empty stdout and only the bounded reason code and LF on stderr
- **AND** Java exposes the code without private messages, causes, suppressed details or partial totals

### Requirement: Projected link coordinates
Audit SHALL use null subrecord for a TSV candidate and the one-based index in the complete XML texts array for an XML candidate. Keep the payload-local logical input number as the record for all candidates from a projection.

#### Scenario: Header and payload boundaries
- **WHEN** two matching TSV members each contain a header and one marked row
- **THEN** the two links have distinct member positions, record 2 and null subrecord even though their accepted output numbers are 1 and 2

#### Scenario: Repeated XML values and review
- **WHEN** the first XML entry yields `[]` and the second yields `["кни́га","","кни́га","а́̀"]` on the origin side
- **THEN** the decision for книга has two supporting links at record 2 with subrecords 1 and 3
- **AND** the malformed review links to record 2 subrecord 4

### Requirement: Projected record lineage
Audit SHALL match each traced projected object to exactly one authorized completed input using contiguous extraction ranges within its input file. Verify header filters, payload boundaries and local input ordinals. Fail with RECORD_FAILED on any inconsistency before publishing findings.

#### Scenario: Filter assigned an output
- **WHEN** a header claims output 1, two inputs claim the same output, or a projected object lacks a matching record event
- **THEN** no comparison result or completed bundle is released

### Requirement: Projected configuration identity
For reviewed TSV and XML findings Audit SHALL bind each input configuration hash to the effective extraction configuration, original role, comparison policy and limits. Preserve existing text and dictionary hashes. Keep selectors, paths, extraction events and run IDs out of the Audit report.

#### Scenario: Changed selection on identical bytes
- **WHEN** two valid pinned profiles select different XML children from the same file with otherwise identical settings
- **THEN** source digests agree while profile and configuration digests differ
- **AND** repeating either selection with a fresh extraction run ID preserves its configuration digest
