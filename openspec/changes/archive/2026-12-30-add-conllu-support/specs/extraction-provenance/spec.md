# Extraction provenance

## ADDED Requirements

### Requirement: CoNLL-U codec identity
Version 1 extraction settings for a CoNLL-U reader or writer SHALL encode `format` equal to `conllu`, `encoding` equal to `UTF-8` and `maxRecordBytes` in that order. Only the reader SHALL append `stripInitialBom`. Omit row and JSON options. Preserve existing digest rules, including effective `header` false for CoNLL-U profile mappings.

#### Scenario: Effective options only
- **WHEN** otherwise identical runs vary unused `maxFields`, JSON options or a writer's BOM flag
- **THEN** their CoNLL-U settings and configuration digests match
- **AND** changing the effective byte budget or reader BOM option changes the configuration digest without changing the mapping digest

#### Scenario: Existing reports
- **WHEN** a caller repeats an existing five-format configuration on the same input after CoNLL-U registration
- **THEN** the effective settings and configuration digest agree with the pre-change values

### Requirement: Sentence lineage
CoNLL-U inputs SHALL count each complete sentence as one decoded input irrespective of comments and row count. CoNLL-U output positions SHALL count accepted sentences. Profile runs SHALL account for one JSON Lines output per successfully projected sentence. Version 1 privacy, totals and failure positions SHALL apply without reporting sentence IDs, comment contents or column values.

#### Scenario: Multiple payloads
- **WHEN** two selected members contain two sentences and one sentence respectively and all three are projected with record detail
- **THEN** the input positions are 1, 2 and 1, each paired with one output at session positions 1, 2 and 3
- **AND** totals show two payloads, three decoded, three completed, zero filtered and three accepted

#### Scenario: Read and mapping failures
- **WHEN** a valid sentence is followed by a structurally invalid sentence in the same payload
- **THEN** the report ends with `READ` and `SYNTAX`, counts only the first sentence as decoded, and identifies input 2 only in record mode
- **AND** if the second sentence instead decodes but a path cannot resolve, it counts as decoded but incomplete and fails at `TRANSFORM` with `IO`

#### Scenario: Write failure after projection
- **WHEN** a valid sentence projects to an object exceeding the JSON Lines writer budget
- **THEN** the run fails at `WRITE` with `LIMIT` without counting that output as accepted
- **AND** summary mode omits the position and neither mode assigns a successful output identity
