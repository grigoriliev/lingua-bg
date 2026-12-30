# Extraction provenance

## ADDED Requirements

### Requirement: Hunspell codec identity

Version 1 extraction settings SHALL include `format` equal to `hunspell-dic` or `hunspell-aff`, `encoding` equal to `UTF-8` and effective `maxRecordBytes` in order. Only readers append `stripInitialBom`. Omit field counts, JSON options and companion metadata. Retain the existing projection digest rules with effective profile `header` false for both roles.

#### Scenario: Role and selection identity
- **WHEN** two profiles use identical ordered fields but select the dictionary and affix members respectively in one stable archive
- **THEN** the complete file fingerprints and projection digests agree, the configuration digests distinguish both the role and selector, and each attempt has its own run ID
- **AND** neither report claims the two resources have been paired

#### Scenario: Applicable options
- **WHEN** a caller changes only unused JSON settings, `maxFields` or a writer BOM option
- **THEN** the configuration digest stays the same
- **AND** changing an effective reader BOM setting or byte budget changes it, while existing six-format configurations keep their prior settings and digests

### Requirement: Hunspell line accounting

Input numbers SHALL count delivered physical lines starting at one per payload. Profile runs SHALL count dictionary count records, blanks and affix comments as completed zero-output filters, and each projected entry or directive as one completed input with one acceptance. Direct Java transforms SHALL retain their own emission counts. Keep source content, flags, rules and file names out of reports.

#### Scenario: Header and duplicates
- **WHEN** each of two selected dictionary members contains a count, a blank and two entries and the profile runs in record mode
- **THEN** each payload has zero-output inputs 1 and 2, followed by inputs 3 and 4 with one output each
- **AND** the output positions span 1 through 4 with eight decoded, eight completed, four filtered and four accepted

#### Scenario: Comments within a class
- **WHEN** an affix class header, comment and matching rule are projected
- **THEN** input 1 maps to output 1, input 2 has null first output and zero acceptances, and input 3 maps to output 2
- **AND** summary mode reports the same totals without individual positions

#### Scenario: Incomplete source block
- **WHEN** an affix file ends after line 3 with another rule required
- **THEN** extraction fails at `READ` with `SYNTAX`, retaining earlier counts and identifying expected input 4 only in record mode
- **AND** there is no fourth callback, synthetic filter, successful output identity or published CLI data file

#### Scenario: Distinguish downstream failures
- **WHEN** a decoded entry cannot resolve a requested path
- **THEN** it counts as decoded but incomplete and fails at `TRANSFORM` with `IO`
- **AND** direct Java output that ends inside an affix class instead fails at `FINISH` with `UNREPRESENTABLE` and retains prior acceptances
