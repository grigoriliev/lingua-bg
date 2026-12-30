# text-and-delimited-formats Specification

## Purpose

Exchange Bulgarian word lists and positional tables as ordered UTF-8 records while preserving their original values for later interpretation.

Examples use `\t`, `\r` and `\n` for tab, carriage return and line feed. Arrays show decoded strings in order.

## Requirements

### Requirement: UTF-8 fidelity
Readers and writers SHALL use strict UTF-8 without replacement, trimming, normalization, case conversion or type inference. Writers SHALL add no byte order mark. Default readers SHALL retain U+FEFF as data. A Java reader option SHALL allow removing exactly one initial UTF-8 byte order mark per payload before parsing.

#### Scenario: Bulgarian spellings
- **WHEN** a caller writes and reads `и`, `ѝ`, `и` followed by U+0300, `кни́га`, a second `кни́га` and ` 001 ` as separate records in each format
- **THEN** all six values retain their original code point sequences and order

#### Scenario: Leading marker
- **WHEN** two initial U+FEFF characters precede a text value
- **THEN** the default reader preserves both and the optional stripping mode preserves one
- **AND** stripping one marker before a quoted initial CSV field allows the opening quote to start the field

#### Scenario: Invalid encoding
- **WHEN** a reader encounters a malformed or incomplete UTF-8 sequence or a writer receives an unpaired surrogate
- **THEN** the operation fails without substituting a replacement character or silently ignoring the invalid input

### Requirement: Record boundaries
Readers SHALL recognize LF, CRLF and bare CR as single record terminators outside quoted CSV fields. They SHALL preserve empty records and return an unterminated final record when present. Writers SHALL terminate every record with LF. Embedded line endings in quoted CSV fields SHALL retain their original characters.

#### Scenario: Empty and blank inputs
- **WHEN** a caller reads zero bytes, one LF and two consecutive CRLF sequences as separate inputs
- **THEN** the respective record counts are zero, one and two
- **AND** a blank record yields the empty string for text and a row of one empty string for either table format

#### Scenario: Mixed endings
- **WHEN** a reader receives `а\r\nб\rв\nг` split into single-byte chunks
- **THEN** it delivers four records and rewriting them yields `а\nб\nв\nг\n`

### Requirement: Plain text lines
The `text` reader SHALL deliver one string per physical line with only the terminator removed. The writer SHALL reject a string containing CR or LF.

#### Scenario: Literal content
- **WHEN** a text input contains `# бележка\n\t"дума", \n`
- **THEN** both records are delivered with the hash, tab, quotes, comma and trailing space intact

#### Scenario: Unrepresentable line
- **WHEN** a caller writes a single string containing an embedded LF
- **THEN** writing fails without splitting it into two records

### Requirement: Positional rows
CSV and TSV SHALL use the same immutable ordered row type with at least one non-null string. Readers SHALL preserve leading, adjacent and trailing empty fields, repeated columns, header-like rows, comments and varying widths. A header or schema SHALL never be inferred.

#### Scenario: Apparent header and uneven rows
- **WHEN** a CSV reader receives `name,name\n,дума,,\n#note\n`
- **THEN** it delivers `["name","name"]`, `["","дума","",""]` and `["#note"]` in order

#### Scenario: Row construction
- **WHEN** a caller constructs a row from a mutable list and later changes the list
- **THEN** the row remains unchanged and callers cannot mutate its fields
- **AND** a zero-field row or a null field is rejected at construction

### Requirement: Comma-separated values
The `csv` format SHALL use commas and double quotes. Quoting starts only at field start. Inside quotes, doubled quotes represent one quote and commas and line endings are data. Only a comma, a record boundary or EOF may follow a closing quote. Writers SHALL quote exactly fields containing comma, double quote, CR or LF and double every embedded quote.

#### Scenario: Multiline and escaped content
- **WHEN** the CSV input is `"а,б","той каза ""да""","ред\r\nдва",\n`
- **THEN** one record contains four fields with values `а,б`, `той каза "да"`, `ред\r\nдва` and the empty string
- **AND** writing that record reproduces the example bytes

#### Scenario: Canonical output
- **WHEN** the CSV reader receives `"дума","", x ` ending at EOF
- **THEN** writing the resulting row produces `дума,, x \n`

#### Scenario: Malformed quoting
- **WHEN** the reader encounters an unclosed quoted field, a quote inside an unquoted field or any character including space between a closing quote and the next comma
- **THEN** it fails on the affected record without delivering it

### Requirement: Literal tab-separated values
The `tsv` format SHALL use a single tab as field separator and apply no quoting or backslash escapes. Writers SHALL reject fields containing a tab, CR or LF.

#### Scenario: Literal punctuation
- **WHEN** TSV input contains `"а"\t\tб,в\t\n`
- **THEN** the first value includes both quote characters, the second and fourth are empty and the third is `б,в`
- **AND** writing the row reproduces the input bytes

#### Scenario: Invalid TSV value
- **WHEN** a caller writes a field with a literal tab or line break
- **THEN** the writer fails without silently escaping it or changing the field count

### Requirement: Per-record bounds
Both directions SHALL enforce positive configurable limits, by default 8388608 encoded bytes per logical record and 65536 fields per row. Count CSV quoting, delimiters and embedded line endings, excluding the record terminator and any explicitly stripped marker. Readers SHALL enforce limits during parsing, including on unterminated input, independently of container budgets.

#### Scenario: Exact limits
- **GIVEN** limits of five bytes and two fields
- **WHEN** reading or writing `а,б\n` in CSV
- **THEN** it succeeds, while `а,бв\n` exceeds the byte limit and `a,,\n` exceeds the field limit

#### Scenario: Quoted record across lines
- **WHEN** an unterminated quoted field crosses the configured byte limit before EOF
- **THEN** the reader reports a limit error without waiting for the end of the stream

### Requirement: Streaming and diagnostics
Handlers SHALL follow the Interchange incremental exchange contract. Format, encoding and limit failures SHALL raise an I/O exception identifying the format, one-based logical record and reason without including record contents. No invalid record SHALL be delivered or requested again. Reader state SHALL reset for each payload.

#### Scenario: Late error
- **WHEN** a valid two-line quoted CSV record precedes an invalid record
- **THEN** the first record is delivered once, the error identifies record 2 and no subsequent record is delivered

#### Scenario: Borrowed streams
- **WHEN** a sink fails on the first record or output fails while writing the first record from a single-use iterable
- **THEN** the original I/O failure propagates, no subsequent record is delivered or requested and supplied streams remain open

#### Scenario: Archive integration
- **WHEN** the same TSV reader processes two selected archive payloads, the first lacking a final newline and the second starting with malformed UTF-8
- **THEN** the first payload's last row is delivered and the second fails at record 1 without leaking state across members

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
