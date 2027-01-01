# word-observations Specification

## Purpose

Define which Bulgarian form occurrences a curator can count from local files and reviewed collections while preserving source restrictions.

## Requirements

### Requirement: Explicit local selection
Audit SHALL accept one direct local regular file with explicit `text` or `hunspell-dic` format, or one reviewed collection with per-input mappings. Each archive boundary requires an exact case-sensitive member name in outermost-first order. Compression consumes no name. Preserve every matching leaf in traversal order with distinct archive positions. Apply resource container limits and integrity checks even to skipped entries.

#### Scenario: Nested duplicates
- **WHEN** a ZIP contains a TAR named `data.tar` with `bg.dic` at positions 1 and 3 and `bg.aff` at 2, and the selection is `data.tar` then `bg.dic`
- **THEN** both dictionary occurrences contribute independently with their respective position chains and no affix records contribute

#### Scenario: Incomplete selection
- **WHEN** a chain is absent for an archive, misses a level, differs in case, names a member in a plain file or yields no leaf
- **THEN** the audit fails with SELECTION_FAILED without a summary

### Requirement: Admission for reviewed forms
For collection counts Audit SHALL apply the local root, pins, identity and mapping checks of audit-sources to all inputs before artifact access. Require language `bg`, only target `form`, and one supported selector (`line: true` for text, `path: ["word"]` for hunspell-dic, a TSV column or an XML text selection). Require fresh M0 PROCESS and TRANSFORM permission for that field with a local in-memory destination and no record evidence. Never retry a refused collection as direct input.

#### Scenario: Later refusal
- **GIVEN** a missing first artifact and a later reviewed input denying transformation
- **WHEN** the collection is submitted for counting
- **THEN** PERMISSION_DENIED precedes artifact access even if a previous source verification succeeded

#### Scenario: Unsupported projection
- **WHEN** a valid pinned mapping selects a lemma, a raw dictionary line, extra targets, XML `path`, CSV, JSON or a language other than bg
- **THEN** the operation fails with BINDING_MISMATCH before artifact access
- **AND** a supported form projection forbidden by its review fails with the applicable scope reason

### Requirement: Reproducible collection observations
Every collection attempt SHALL verify all whole artifacts before decoding any, apply the pinned container and reader settings in collection order and recheck whole files and stability before success. Apply the same path and byte safeguards as source verification. A prior receipt SHALL confer no authorization. Emit only local aggregate counts without persistent evidence.

#### Scenario: Relocation
- **WHEN** a reviewed text file and a selected zipped dictionary are copied with their pinned metadata to another stable root
- **THEN** both roots produce equal totals and unrelated files make no contribution

#### Scenario: Drift
- **WHEN** a byte outside the selected member changes after a successful run or an artifact digest differs at final recheck
- **THEN** the affected attempt fails with DIGEST_MISMATCH and returns no counts

### Requirement: One form candidate per data record
Audit SHALL decode strict UTF-8 per payload with the selected format's default settings unless the pinned profile overrides them. Use each complete text line or decoded dictionary word once. Count each dictionary count record as a header and each blank record as layout. Ignore flags and morphology. Never derive forms from affixes or split phrases.

#### Scenario: Dictionary payloads
- **WHEN** two selected dictionary payloads each contain `0001`, a blank, `книга/A st:кни́га` and `бял дом`
- **THEN** totals include two headers, two layout records, two unmarked forms and two phrases despite the estimates and accented morphology

#### Scenario: Independent reader settings
- **WHEN** two matching dictionaries start with a UTF-8 BOM
- **THEN** a pinned stripInitialBom setting of true removes one per payload and both headers parse
- **AND** the default dictionary reader rejects the first such header

### Requirement: Single Bulgarian form
Audit SHALL classify whitespace-only candidates as layout, strip outer Unicode White_Space for analysis and count remaining internal whitespace as a phrase. For remaining candidates apply the stress exclusions first. Accept the Core comparison spelling only if it consists of modern Bulgarian letters in either case with optional attached Unicode marks and single internal U+002D hyphens between letter groups. Count every other candidate as other.

#### Scenario: Form boundaries
- **WHEN** text lines are `  град  `, `по-добъ́р`, `маи\u0306ка́`, `бял\u00A0дом`, a tab and an empty line
- **THEN** three forms are eligible, two marked, with one phrase and two layout records

#### Scenario: Other tokens
- **WHEN** lines contain `123`, `книгa` with Latin a, `град!`, `-дом`, `дом-`, `а--б` and `#знак`
- **THEN** all seven count as other and none contributes to coverage

### Requirement: Bounded synchronous delivery
Audit SHALL share one traversal per input across counters, decode each selected payload once and release owned resources on every exit. Keep memory independent of total record and distinct spelling counts within configured traversal, metadata and record bounds. Borrow payload streams only during delivery.

#### Scenario: Large independent runs
- **WHEN** plain and archived inputs containing distinct forms larger in aggregate than the available heap are counted
- **THEN** totals match independently computed expectations without collecting a vocabulary or staging lexical data
- **AND** concurrent invocations have independent totals and failures

### Requirement: Reviewed lexical projection
Audit SHALL apply version 1 profile semantics to the sole reviewed target. Accept TSV with a named column when header is true or a one-based index otherwise. Accept XML with a texts selector relative to each record selected by recordPath or the document root by default. Preserve all selected strings in order, including duplicates and empty strings.

#### Scenario: Independent header resolution
- **WHEN** matching TSV members have headers `form,pos` and `pos,form` (tab-separated) and each supplies the same form with a different tag
- **THEN** two headers are filtered and two occurrences reach classification, with no tag contributing to the audit
- **AND** a headerless profile selecting index 2 uses the second cell starting with the first row

#### Scenario: Repeated texts
- **WHEN** the selection is `["form"]` on `<entry><form>к<b>ни</b>га</form><form/><form>книга</form></entry>`
- **THEN** one accepted object supplies three candidates in order, `книга`, the empty string and `книга`
- **AND** an entry with no matching child supplies an empty array and zero candidates

### Requirement: Complete projected input
Audit SHALL reconcile projected JSON Lines with successful extraction totals and byte identities before accepting results. Each completed input contributes one output except each enabled TSV header, which contributes zero. Use summary provenance for counts, aggregate comparison and TSV findings. Use record provenance only for authorized JSON Lines findings. Keep projection data and extraction reports transient.

#### Scenario: Restricted evidence
- **WHEN** the reviewed fields permit processing and transformation but deny tracing
- **THEN** stress counts succeed without collecting record links or enabling record reports

#### Scenario: Incomplete extraction
- **WHEN** a header is missing or invalid, a selected column is absent, XML fails after an earlier entry, or projected counts or output digest disagree
- **THEN** Audit fails with RECORD_FAILED without partial results or findings
- **AND** unread inputs do not count as exclusions

#### Scenario: Archive without an exact chain
- **WHEN** the reviewed source is a compressed archive with no member names in its profile
- **THEN** Audit rejects it with SELECTION_FAILED before decoding lexical records
