# Text and delimited formats

## ADDED Requirements

### Requirement: Built-in streaming output
The default and configured Java registries SHALL expose session-capable writers for `text`, `csv` and `tsv`. Given the same format, options and sequence, session output SHALL match the existing iterable encoding byte for byte. Each accepted record SHALL be validated and written with its LF terminator before acceptance returns. Finish and close SHALL add no bytes for these three formats.

#### Scenario: Equivalent output
- **WHEN** a caller writes the same representable values through both APIs for each format, including empty values, duplicates, `и`, `ѝ`, combining accents and quoted multiline CSV
- **THEN** the bytes match the existing UTF-8 dialect examples and each other, with no added marker or extra record

#### Scenario: TSV to CSV
- **WHEN** the pipeline directly transfers TSV input `книга\tа,б\nкнига\t\n` to CSV, where `\t` denotes a tab and `\n` denotes LF
- **THEN** the output is `книга,"а,б"\nкнига,\n` with the first line written before the second record is accepted

#### Scenario: Empty session
- **WHEN** an empty session is finished and closed for any built-in writer
- **THEN** the output remains empty and the caller retains ownership of final flushing and closing

### Requirement: Output record diagnostics
Built-in sessions SHALL enforce the configured limits and representation rules independently for each emitted record. A codec error SHALL identify the output format, reason and one-based attempted output position within the session. The failing record SHALL contribute no bytes on validation failure. Input codec errors SHALL retain their original per-payload numbering.

#### Scenario: Expansion and filtering
- **WHEN** a transform skips one row, emits two valid TSV rows and then emits a field containing a tab
- **THEN** the failure identifies TSV output record 3 with reason `UNREPRESENTABLE` and only the two valid rows are present

#### Scenario: Configured limits
- **WHEN** the second output record exceeds the configured CSV byte limit after quoting or the field count limit
- **THEN** the session fails with reason `LIMIT` at record 2 and a fresh session starts at record 1

#### Scenario: Input and output positions
- **WHEN** an archive's second selected payload starts with malformed UTF-8 after several successful emissions from the first payload
- **THEN** the original reader exception still identifies input record 1 of that payload

#### Scenario: Underlying I/O failure
- **WHEN** the destination stream fails partway through an encoded record
- **THEN** the original I/O exception propagates, a partial record may remain and no later record is written
