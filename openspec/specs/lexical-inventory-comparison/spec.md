# lexical-inventory-comparison Specification

## Purpose

Let curators measure overlap between reviewed Bulgarian spelling inventories and distinguish new vocabulary from repeated source coverage.

## Requirements

### Requirement: Reviewed comparison admission

Audit SHALL accept one local version 1 collection under audit-sources path, pin, identity and ordered binding checks. Require bg and authorize PROCESS and TRANSFORM on every projected field and COMPARE on each selected form or lemma before opening any artifact. Default to memory with no record evidence. Local examples additionally require RETAIN and TRACE on each compared field. Never collect record links, retry directly or silently downgrade.

#### Scenario: Later denial
- **WHEN** an earlier artifact is absent and a later input denies COMPARE despite identical declared bytes
- **THEN** PERMISSION_DENIED precedes artifact access and no result is released

#### Scenario: Restricted originals
- **WHEN** one review allows aggregate use but denies RETAIN or TRACE
- **THEN** aggregate comparison succeeds on valid inputs without lexical strings in the result and an example request fails before artifact access
- **AND** denying only record order, identifiers and positions permits both modes

### Requirement: Comparable selections

Audit SHALL accept word-observations selections with one form or lemma target for text, Hunspell word, TSV and XML. For multi-target TSV and XML apply lexical-feature-coverage binding and width rules. Expand form and lemma independently. Each input ID represents one reviewed source selection. Compare each unordered pair of selections for each role mapped by either. Report MISSING_ROLE with null metrics where only one maps it.

#### Scenario: Independent roles
- **WHEN** XML supplies two identical forms and one lemma in an entry and TSV supplies two analyses of that form with no lemma mapping
- **THEN** each input has two form occurrences and one distinct form, and lemma comparison reports MISSING_ROLE
- **AND** a lemma-only text input compares with the XML lemma and shares no comparable role with the TSV input

#### Scenario: Invalid binding
- **WHEN** a collection maps Hunspell flags, an XML path instead of texts, an unsupported format or a multi-target TSV with inconsistent maxFields
- **THEN** comparison fails with BINDING_MISMATCH before artifact access

### Requirement: Two spelling inventories

Audit SHALL count occurrences by word-observations disposition for each mapped role, separating filtered headers. Include every marked and unmarked eligible candidate once per distinct key per input and role under each rule. EXACT uses the decoded candidate before trimming. CORE uses the case-sensitive Bulgarian comparison spelling after outer whitespace removal. Exclude layout, phrases, standalone grave i, malformed marks and other tokens from both sets.

#### Scenario: Entirely unmarked
- **WHEN** A supplies ` град `, `град`, `град` and B supplies `град`, `Град`
- **THEN** A has three unmarked occurrences, two EXACT keys and one CORE key, B has two keys under each rule and each intersection has one key

#### Scenario: Exclusions
- **WHEN** a selected text contains a blank, `бял дом`, `ѝ`, `а́́`, Latin-mixed `книгa` and `бял-дом`
- **THEN** each exclusion category counts once and only the hyphenated word enters either inventory

### Requirement: Pairwise overlap

For each comparable pair and rule Audit SHALL return left and right sizes, intersection, union, leftOnly and rightOnly as set cardinalities and Jaccard as the unreduced intersection over union. For a zero union return null Jaccard and EMPTY_UNION while preserving all counts. A mapped role with no eligible values is measured.

#### Scenario: Roadmap ZIP archives
- **WHEN** text A supplies `кни́га вода́ въ́лна град планина́ планина́` on separate lines and dictionary B has header 5 then `книга/A вода́ вълна́ град река́` as separate entries
- **THEN** both sizes are five under both rules and B has one header
- **AND** EXACT has intersection 2, union 8, three exclusive keys per side and Jaccard 2/8
- **AND** CORE has intersection 4, union 6, one exclusive key per side and Jaccard 4/6

#### Scenario: Empty measured inputs
- **WHEN** two mapped form selections yield no eligible words
- **THEN** all six counts are zero and similarity is undefined with EMPTY_UNION
- **WHEN** only the right selection gains one eligible key
- **THEN** Jaccard becomes 0/1 and rightOnly becomes one

### Requirement: Family coverage and credit

Audit SHALL retain input ID, source identity, family ID, credit and notices per selection. Union member sets by known family ID, role and rule and apply the same pair metrics between families. Report distinct known family count and unresolved input count. Keep unknown families outside family metrics. For each input report whether it introduces a known family and how many keys it adds to the union of preceding inputs per role and rule. Never infer ancestry from bytes.

#### Scenario: Mirror and later edition
- **WHEN** three selections in one known family supply respectively `град`, a mirror of `град`, then `град село` as two lines
- **THEN** all three credits remain, additions are 1, 0, 1 under both rules, only the first introduces a family and the family has two keys
- **AND** adding a second family containing only `село` gives family similarity 1/2 and adds zero keys and one family

#### Scenario: Unknown upstream
- **WHEN** two inputs declare family `unknown` with identical bytes
- **THEN** their source comparison remains available with two unresolved inputs, zero known families and no family pair

### Requirement: Collision diagnostics

Audit SHALL count groups of distinct originals across the collection per role and diagnostic, retaining only groups with at least two variants. On eligible originals compare outer-trimmed strings for WHITESPACE, root-lowercased trimmed strings for CASE and CORE keys for STRESS. For CASE and STRESS require distinct trimmed variants, and for STRESS require a marked variant. Diagnostic equivalence SHALL never expand overlap.

#### Scenario: Independent effects
- **WHEN** inputs supply `град`, ` град `, `Град`, `кни́га`, `книга` and another `книга`
- **THEN** there is one group each for WHITESPACE, CASE and STRESS and the pooled CORE set has three keys

### Requirement: Excluded candidate diagnostics

Audit SHALL also compare outer-trimmed distinct variants for BOUNDARY by removing Unicode White_Space and ASCII hyphens, and MIXED_SCRIPT by replacing Latin a, e, o, p, c, x and uppercase equivalents with matching Cyrillic letters preserving case. Require a resulting eligible word and a changed variant, with both Latin and Cyrillic letters in at least one variant for MIXED_SCRIPT. Count each group once per role and category.

#### Scenario: Diagnostic matches only
- **WHEN** one source supplies `книгa` ending in Latin a and `бял дом` and another supplies `книга` and `бял-дом`
- **THEN** one mixed-script and one boundary group are reported while the first source contributes zero eligible keys

### Requirement: Authorized examples

On explicit request Audit SHALL include a deterministic example for every collision group with the first two distinct original values in Java String order and their supporting input IDs in collection order. For trimmed diagnostics select the first original per distinct trimmed variant. Provide no positions, record identifiers or occurrence order. Default results SHALL omit examples and derived key text.

#### Scenario: Repeated evidence
- **WHEN** two authorized sources repeat the same case variants in reverse record order
- **THEN** the example preserves both spellings and both supporting source IDs for each with identical ordering across runs

### Requirement: Complete bounded execution

Audit SHALL verify all whole artifacts before decoding, enforce exact archive selection and integrity, reconcile projected counts and bytes, and recheck whole files before success. Enforce finite run limits for memberships, retained text, pair results and encoded output with checked nonnegative 64-bit counts. Fail with LIMIT on excess or overflow without spill or partial results. Close owned resources and isolate concurrent runs.

#### Scenario: Late failure
- **WHEN** a later XML payload fails after earlier groups, an archive selector misses or final digest verification finds drift in skipped bytes
- **THEN** fail respectively with RECORD_FAILED, SELECTION_FAILED or DIGEST_MISMATCH and withhold all metrics and examples

#### Scenario: Capacity
- **WHEN** a duplicate repeats at the membership limit
- **THEN** occurrences increase without charging another membership
- **AND** exceeding any budget fails the entire request without truncation

### Requirement: Public results

Audit SHALL expose immutable Java results and equivalent deterministic UTF-8 JSON through `inventory --collection FILE --root DIR [--examples]`. On success exit 0 with empty stderr and one LF-terminated object containing schemaVersion 1, collectionId, inputs, families, knownFamilies, unresolvedInputs, sourcePairs, familyPairs and diagnostics. Order inputs by declaration, families by first appearance, pairs by increasing indices, form before lemma and EXACT before CORE.

#### Scenario: Launch parity
- **WHEN** the same valid request runs on the classpath and module path
- **THEN** stdout bytes agree and all metrics and attributions match the Java result, including empty pair lists for a single source

#### Scenario: Safe rejection
- **WHEN** options are malformed or repeated
- **THEN** exit 2 with usage on stderr and empty stdout
- **WHEN** admission or processing fails
- **THEN** exit 1 with empty stdout and one JSON line on stderr containing only schemaVersion 1 and the safe failure code also available to Java callers
