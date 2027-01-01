# lexical-feature-coverage Specification

## Purpose

Let curators measure supplied lexical evidence per reviewed Bulgarian input while keeping record, unit and feature counts distinct.

## Requirements

### Requirement: Reviewed collection admission
Audit SHALL apply audit-sources local root, pin, identity and ordered target checks for all inputs before artifact access. Require bg, PROCESS and TRANSFORM on every projected field for local memory with no record evidence. Verify all whole artifacts before decoding any, honor pinned traversal limits and exact member chains at every archive level and recheck whole files and stability before success. Never retry as direct input.

#### Scenario: Later denied field
- **GIVEN** a missing first artifact and a later review allowing processing but forbidding transformation of tag
- **WHEN** profiling starts
- **THEN** FIELD_FORBIDDEN precedes artifact access and no progress or result is returned
- **AND** denying only TRACE, RETAIN and COMPARE does not prevent aggregate profiling of otherwise authorized valid inputs

#### Scenario: Repeated members and drift
- **WHEN** two matching archive members supply identical rows
- **THEN** both contribute in traversal order within their input
- **AND** a missing archive selector or unmatched chain fails with SELECTION_FAILED and changed bytes outside the selection fail whole-file verification with DIGEST_MISMATCH

### Requirement: Supported projections
Audit SHALL accept version 1 TSV columns or indices and XML texts only. Require form and allow lemma, pos, tag, pronunciation, notation, syllabification, sense, translation, identifier, frequency and scale as case-sensitive targets. Require pronunciation for notation and frequency for scale. Reject unsupported bindings with BINDING_MISMATCH before artifact access. Target names declare meaning independently of physical names.

#### Scenario: Unsupported bindings
- **WHEN** a collection specifies another language, a JSON or CoNLL-U profile, an XML path selector, a missing form binding, scale alone or an unknown extra target
- **THEN** profiling fails before decoding even if general extraction accepts the profile

#### Scenario: Strict TSV width
- **WHEN** a TSV profile omits maxFields, sets it unequal to the target count or repeats a selector
- **THEN** admission fails with BINDING_MISMATCH
- **WHEN** the admitted profile selects N distinct named columns with header enabled or indices 1 through N without a header
- **THEN** each payload resolves its own header if enabled, filters it once and requires exactly N cells on every row including that header
- **AND** extra cells including trailing empty ones, short rows, missing required headers and invalid headers fail with RECORD_FAILED

### Requirement: Identified units
Audit SHALL count one analysis per TSV data row or one entry per selected XML record. Count nonblank lemma and form occurrences independently, preserving duplicates and expanding each XML selection separately. Count distinct nonblank form spellings by exact decoded string per input. Blank means empty or entirely Unicode White_Space. Count blank selections separately by role. Report unsupported units as unmeasured.

#### Scenario: Two analyses
- **WHEN** the header lemma, form, pos, tag precedes rows with identical form коса and distinct POS tags in a four-column TSV
- **THEN** decoded and completed are 3, filtered is 1, accepted is 2 and there are two analyses, two form occurrences, one spelling and two observed POS values
- **AND** no entry, paradigm, multiword unit, title or subword count is inferred

#### Scenario: Repeated XML values
- **WHEN** one selected entry supplies one lemma, two copies of книга as forms, one empty form and three senses
- **THEN** one accepted record yields one entry, one lemma occurrence, two form occurrences, one blank form and one spelling
- **AND** sense coverage is one observed entry out of one eligible entry and there are no inferred analyses
- **WHEN** another entry supplies no matching form element
- **THEN** it adds one entry and zero form candidates

#### Scenario: Exact identity
- **WHEN** one input supplies град, Град, град with a trailing space and гра́д and a second input repeats град
- **THEN** their spelling counts are four and one respectively even when their source IDs match

### Requirement: Feature accounting
For each mapped annotation target other than lemma and form, Audit SHALL measure presence once per analysis or entry. Count eligible as observed plus missing plus unverified plus conflicting. Report exclusions by reason outside eligible. Unmapped targets SHALL be explicitly unmeasured with absent counts. An observed value indicates supplied evidence only. Never infer marks, phonemes, syllables or semantic agreement.

#### Scenario: Empty and absent evidence
- **WHEN** one TSV analysis has nonblank pos and tag, blank syllabification and no translation binding
- **THEN** pos and tag each have one observed, syllabification has one missing and translation is unmeasured
- **AND** a header-only input reports zero eligible for each mapped feature with no invented fraction

#### Scenario: Repeated evidence
- **WHEN** an XML entry supplies multiple nonblank senses, translations, identifiers, pronunciations or syllabifications
- **THEN** each such feature contributes at most one observed unit, ignoring blanks and preserving alternatives without inventing conflicts
- **AND** a mapped selection containing only blanks or no matches contributes one missing for that feature

### Requirement: Qualified evidence
Audit SHALL measure notation and scale separately when mapped, excluding units without their respective pronunciation or frequency as inapplicable. A present pronunciation or frequency with no nonblank qualifier is unverified. A single distinct nonblank qualifier applies to the whole unit. Multiple distinct notations or scales make the applicable pair conflicting, as do multiple distinct frequencies. Use exact strings and no conversion.

#### Scenario: Frequency context
- **WHEN** four entries respectively supply frequency 0 with scale count, frequency 4 with blank scale, frequencies 2 and 3 with scale count, and blank frequency with scale count
- **THEN** frequency has four eligible, one observed, one unverified, one conflicting and one missing
- **AND** scale has three eligible, one observed, one missing, one conflicting and one inapplicable exclusion

#### Scenario: Pronunciation context
- **WHEN** an entry has two pronunciations with one shared IPA notation
- **THEN** both features are observed once
- **WHEN** notation is unmapped or supplies two different nonblank labels
- **THEN** the former yields unverified pronunciation and unmeasured notation, and the latter yields one conflict for each

### Requirement: Form stress
Audit SHALL apply word-observations and stress-coverage classification to every selected form string. Report marked as observed and eligible unmarked as missing. Exclude layout, phrases, standaloneGraveI, malformed and other with separate counts. Keep blank form accounting consistent with layout. Stress evidence SHALL never establish pronunciation.

#### Scenario: Mixed forms
- **WHEN** an entry supplies кни́га, град, бял дом, ѝ, an empty form, а with repeated acute accents and 123
- **THEN** stress has two eligible, one observed, one missing and one of each exclusion, independently of entry coverage
- **AND** no pronunciation binding means unmeasured pronunciation

### Requirement: Bounded complete results
Audit SHALL expose immutable Java aggregates via LexicalFeatureCoverage.profile(SourceCollection, Path). Reconcile SUMMARY extraction counts and byte identities before releasing any results. Use checked nonnegative long counts and per-input limits of 100000 exact spellings and 16777216 UTF-8 bytes of distinct spelling text. Close all owned resources on every exit. Keep attempts independent and all lexical data transient.

#### Scenario: Limits and isolation
- **WHEN** duplicate rows arrive at either exact limit
- **THEN** they still count and the next distinct key exceeding a limit or counter overflow fails with LIMIT without truncation or disk spill
- **AND** a concurrent invocation retains independent counts and limits

#### Scenario: Late failure
- **WHEN** an extraction digest, count or completion check fails, or a later input fails
- **THEN** no lexical summary for any input is released and inconsistent extraction evidence gives RECORD_FAILED

### Requirement: Aggregate command
On both launch paths Audit SHALL accept exactly `profile --collection FILE --root DIR` in order with local arguments. Success returns status 0, empty stderr and one compact UTF-8 JSON object followed by LF with schemaVersion 1, collectionId and inputs in declaration order. Java and CLI SHALL agree. Never expose lexical values, record links, positions, paths, member names or private error details.

#### Scenario: Stable result shape
- **WHEN** a valid collection is profiled
- **THEN** each input has inputId, progress (payloads, decoded, completed, filtered, accepted), units (analysis, entry, lemma, form, spelling, paradigm, multiword, title, subword), blanks (lemma, form) and features (pos, tag, stress, pronunciation, notation, syllabification, sense, translation, identifier, frequency, scale) in the stated order
- **AND** unmeasured items are null, measured units and blank counts are integers and each measured feature contains unit (analysis, entry or form), eligible, observed, missing, unverified, conflicting and excluded with integer counts by applicable reason including zeros

#### Scenario: Invalid invocation and compatibility
- **WHEN** arguments are missing, repeated, misplaced, extra or use stdin or URLs
- **THEN** exit 2 before access with empty stdout and only `Usage: lingua-bg-audit profile --collection FILE --root DIR` and LF on stderr
- **AND** existing help, version, source, stress, compare and option-first Turtle behavior remain unchanged

### Requirement: Safe failure progress
Operational failures SHALL expose only a safe code and optional aggregate progress in Java, without causes or suppressed details. CLI SHALL exit 1 with empty stdout and one compact UTF-8 JSON object plus LF on stderr containing schemaVersion 1, code, progress and unread. Unread SHALL be null. Use trusted SUMMARY failure totals for the failing extraction only, otherwise null progress. Never report a complete rejection rate.

#### Scenario: Fatal read after one row
- **WHEN** malformed UTF-8 follows a valid header and one complete row in a plain TSV with further unread bytes
- **THEN** RECORD_FAILED includes progress of one payload, two decoded, two completed, one filtered and one accepted, with unread unknown and no lexical counts

#### Scenario: Failed selection during transformation
- **WHEN** a short row follows the same header and valid row
- **THEN** decoded becomes three while completed remains two, with no additional filter or acceptance
- **AND** collection load, permission and preflight failures instead preserve their existing safe codes with null progress
