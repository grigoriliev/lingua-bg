# Spec Delta

## ADDED Requirements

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
