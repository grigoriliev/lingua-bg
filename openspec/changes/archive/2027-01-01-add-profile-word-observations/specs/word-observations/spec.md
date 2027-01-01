# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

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
