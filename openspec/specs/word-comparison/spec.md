# word-comparison Specification

## Purpose

Compare supplied Bulgarian spellings and stress variants across two local selections while respecting each source's reviewed uses.

## Requirements

### Requirement: Independent comparison inputs
Audit SHALL accept on each side a caller-authorized direct file with explicit language and role or a reviewed collection with its own root. Require `bg` and one role per side, `form` or `lemma`. Use the word-observations selection and decoding rules for text lines, Hunspell words and, only in reviewed collections, TSV columns and XML texts, with the declared role as sole target. Different roles require an explicit ordered A-to-B mapping that uses A's role as common role.

#### Scenario: Mixed sources
- **WHEN** a direct Bulgarian text ZIP and a reviewed dictionary collection select different member chains
- **THEN** each uses its own settings, including every matching leaf and excluding flags, morphology and headers from the vocabulary

#### Scenario: Role mismatch
- **WHEN** A contains forms and B contains lemmas without a matching mapping
- **THEN** comparison fails with INCOMPATIBLE_ROLE before artifact access
- **WHEN** the caller supplies `form=lemma`
- **THEN** both sides group as forms while each review still applies to its original target

#### Scenario: Unsupported collection
- **WHEN** an input declares another language, mixed roles within a side, extra targets or an unsupported selector
- **THEN** comparison fails with BINDING_MISMATCH before artifact access

#### Scenario: Repeated rows and repeated elements
- **WHEN** reviewed A selects two TSV rows with form `кни́га` and different unselected POS tags after a header and reviewed B selects `книга` and `вода́` from one XML entry as forms
- **THEN** A has one header, coverage 2/2 and one marked key with pattern [1] counted twice, and B has coverage 1/2 and two keys
- **AND** A to B has one UNMARKED_ONLY decision and B to A has one ABSENT decision for вода, identically in all three modes

#### Scenario: Mixed formats under a role mapping
- **WHEN** reviewed A combines text and TSV forms and reviewed B selects XML lemmas
- **THEN** a `form=lemma` mapping permits comparison under the original field grants and omission fails with INCOMPATIBLE_ROLE before artifact access
- **AND** direct TSV and XML remain unsupported

#### Scenario: Evidence limits across formats
- **WHEN** a reviewed XML input permits all required operations except record positions
- **THEN** aggregate and TSV comparisons can proceed with summary provenance
- **AND** JSON Lines fails with EVIDENCE_FORBIDDEN before any artifact access or output creation

### Requirement: Authorization across both sides
Audit SHALL check all pinned bindings and M0 grants on both sides before artifact access or output. Require PROCESS, TRANSFORM and COMPARE on each original field. Aggregate mode uses memory with no record evidence. Local findings additionally require RETAIN and TRACE for persistent source evidence. JSON Lines requires RECORD_LINKS. TSV uses no record evidence. Never downgrade a refusal, infer authorization from identical bytes or retry as direct input.

#### Scenario: Later refusal
- **WHEN** A is missing and B has only A3 processing and transformation grants
- **THEN** PERMISSION_DENIED precedes any attempt to open A or create a run

#### Scenario: Restricted evidence
- **WHEN** all requested operations are granted but positions are forbidden
- **THEN** JSON Lines fails with EVIDENCE_FORBIDDEN before evidence collection
- **AND** an independently requested aggregate or TSV comparison can proceed without recording any order, identifiers or positions of records

### Requirement: Complete artifacts
Audit SHALL verify whole-file sizes, SHA-256 and stability on both sides before decoding any input and recheck before success. Enforce audit-sources pins and path safeguards for collections and local regular files for direct input. Decode each selected payload once and finish all integrity checks.

#### Scenario: Changed skipped bytes
- **WHEN** a reviewed archive changes outside the selected member and its final hash differs from the pin
- **THEN** comparison fails with DIGEST_MISMATCH without a result

### Requirement: Counted patterns
Audit SHALL apply the stress-coverage dispositions and totals independently per side. Group every eligible occurrence by language, common role and case-sensitive Core comparison spelling. Count each entire ordered list of vowel positions as one pattern, including the empty list. Count distinct keys and keys with at least one nonempty pattern. Preserve multiple positions as a review flag and keep malformed marks outside eligible groups.

#### Scenario: Equivalent accents and case
- **WHEN** one side supplies `вода́`, `вода̀`, `вода`, `Вода́` and `ѝ`
- **THEN** two keys are marked, lowercase has pattern [2] twice and [] once, and standaloneGraveI is one

#### Scenario: Multiple and malformed accents
- **WHEN** A has `пла́нина̀` and B has `пла́нина`, `планина́` and a repeated accent on the final vowel of another copy
- **THEN** A's [1,3] counts once with multiple set, B has two distinct eligible patterns and one malformed exclusion, and the marked sets are disjoint

### Requirement: Directional coverage
Audit SHALL decide once per marked key on the origin side. Classify no eligible counterpart as ABSENT and only empty patterns as UNMARKED_ONLY. Otherwise compare sets of nonempty patterns. Use DISJOINT for no common pattern, PARTIAL for some but not all origin patterns covered, and COVERED for an origin subset. Extra target patterns and multiplicities cannot invalidate coverage. Reversing direction exchanges origin and target.

#### Scenario: Roadmap archives
- **WHEN** A contains `кни́га вода́ въ́лна град планина́ планина́` one per line and B has header 5 then `книга/A вода́ вълна́ град река́` one per entry
- **THEN** A has 5/6 marked occurrences and 4/5 marked keys, B has 3/5 and 3/5 with one header
- **AND** A to B gives ABSENT for планина twice supported, UNMARKED_ONLY for книга, DISJOINT for вълна and COVERED for вода
- **AND** B to A gives ABSENT for река, DISJOINT for вълна and COVERED for вода

#### Scenario: Additional variant
- **WHEN** B also includes `въ́лна`
- **THEN** вълна is COVERED from A and PARTIAL from B

#### Scenario: No marked origin
- **WHEN** A is empty or contains only unmarked `град`
- **THEN** A has zero or one distinct key respectively and all five A to B decision counts are zero

### Requirement: Finite comparison state
Audit SHALL enforce finite configurable ceilings across both sides for distinct groups, patterns, retained text and position data, trace occurrences and encoded finding size. Reject an excess or arithmetic overflow with LIMIT without truncation, sampling or disk spill. Counts SHALL be checked nonnegative 64-bit integers.

#### Scenario: One frequent word
- **WHEN** a trace permits two occurrences and three copies of a single word arrive
- **THEN** comparison fails with LIMIT even though there is only one key
- **AND** an aggregate request with the same limits counts all three without collecting links
