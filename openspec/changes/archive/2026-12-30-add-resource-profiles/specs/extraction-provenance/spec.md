# Extraction provenance

## ADDED Requirements

### Requirement: Profile identity in version 1 reports

Profile runs SHALL use the existing report schema and events. The resource id, release, source and rights references SHALL populate the corresponding declarations. Profile `id` and `version` SHALL supply `transformId` and `transformRevision`. The effective projection digest SHALL supply `transformSettingsSha256`. Missing optional labels SHALL be null. Only the caller can supply a software revision.

#### Scenario: Summary without private configuration
- **WHEN** a caller uses profile `bg-demo` version `2` with a private archive selector and named column
- **THEN** the start event declares that transform and revision and includes effective container, reader, writer and transform settings in the existing configuration digest
- **AND** the report omits the profile file, raw selectors, field names, values and locations in summary mode

#### Scenario: Change the resource declaration
- **WHEN** two runs differ only in declared release
- **THEN** the release label changes while the mapping and configuration digests remain the same
- **AND** each source fingerprint still covers its entire original file

### Requirement: Reproducible profile projection digest

The projection digest SHALL be lowercase hexadecimal SHA-256 of compact built-in UTF-8 JSON without a terminator. Encode `schemaVersion`, effective `header` (false when absent) and `fields` in that order. Each field SHALL encode `target` then the applicable selector and its value. Preserve field and path order, use decimal integers and retain exact decoded strings.

#### Scenario: Equivalent profile spellings
- **WHEN** profiles vary only by whitespace, object key order, equivalent string escapes or omission of a default
- **THEN** their projection and configuration digests agree

#### Scenario: Separate mapping from reader configuration
- **WHEN** a target, selector, field order or effective header changes
- **THEN** both digests reflect the new mapping
- **AND** changing only an applicable reader limit changes the configuration digest while preserving the projection digest

### Requirement: Profile record accounting

A valid header SHALL count as a completed filtered input. A successful data record SHALL count as one completed input with one accepted output. Mapping failures SHALL stop processing at stage `TRANSFORM` with reason `IO` and preserve existing partial totals and position privacy.

#### Scenario: Trace header handling across members
- **WHEN** two selected members each contain a valid header and one data row in record mode
- **THEN** each payload has input 1 with null first output and zero outputs, then input 2 with one output
- **AND** first outputs are 1 and 2 across the run and totals are two payloads, four decoded, four completed, two filtered and two accepted

#### Scenario: Fail on a short row
- **WHEN** a decoded row lacks a selected column
- **THEN** the input counts as decoded only, with no completion event or output for that row
- **AND** the failure includes its known payload and input positions only in record mode

#### Scenario: No header available
- **WHEN** an empty payload requires a header
- **THEN** the failure counts the payload without inventing a decoded record or filter
- **AND** record mode identifies the payload with a null input position
