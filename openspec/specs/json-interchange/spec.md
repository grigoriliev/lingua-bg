# json-interchange Specification

## Purpose

Exchange nested linguistic records as JSON documents, arrays of records or JSON Lines while preserving value types and source order across the streaming pipeline.

## Requirements

### Requirement: Typed JSON values
Both formats SHALL use one immutable Java value type representing objects, arrays, strings, numbers, booleans and explicit JSON null. Preserve object encounter order, repeated array elements, exact valid number tokens and decoded Unicode sequences without normalization. Reject duplicate object names after escape decoding at every depth.

#### Scenario: Missing and explicit values
- **WHEN** a caller reads and rewrites `{"form":"ѝ","sense":null,"labels":["а","а"],"active":false}`
- **THEN** the four members retain their order and types, both labels survive and the absent member `lemma` remains distinct from `sense`

#### Scenario: Precision and spelling
- **WHEN** a record contains `[9007199254740993,1.2300,1e+07,-0,"001","и","ѝ","ѝ","кни́га"]`
- **THEN** rewriting preserves each numeric token, the string type of `"001"` and every decoded code point

#### Scenario: Duplicate names
- **WHEN** an input record contains `{"nested":{"a":1,"\u0061":2}}`
- **THEN** a syntax failure occurs before delivery of the record and neither value silently replaces the other

### Requirement: Strict JSON encoding
Readers SHALL accept only strict UTF-8 JSON with no leading byte order mark. Writers SHALL emit compact UTF-8 with no marker, insignificant whitespace or physical newlines inside a record. Reject invalid UTF-8, unpaired surrogates, invalid escapes, comments, trailing commas, unquoted names, nonfinite numbers and invalid number syntax.

#### Scenario: Escape handling
- **WHEN** a JSON string contains an escaped newline, quotation mark, backslash and a valid escaped surrogate pair
- **THEN** the decoded characters survive a write and read cycle without splitting the record

#### Scenario: Invalid values
- **WHEN** a record includes a lone escaped surrogate, invalid UTF-8, a leading marker, `NaN`, `01` or `[1,]`
- **THEN** the reader fails without substituting characters or delivering that record

### Requirement: Whole JSON documents
By default `json` SHALL represent exactly one complete value per payload, including any top-level scalar, object or array. Validate the entire document before delivery. A writer SHALL accept exactly one value and emit its compact encoding on successful finish with no appended newline.

#### Scenario: Root array remains intact
- **WHEN** a multiline document containing `[1,[2,3],null]` is read with default settings
- **THEN** the caller receives one array record and writing it yields `[1,[2,3],null]`

#### Scenario: Invalid document
- **WHEN** input is empty, whitespace only, truncated or contains a second root value
- **THEN** reading fails at record 1 without a callback

#### Scenario: Document output cardinality
- **WHEN** the caller finishes with no value or attempts to accept a second value
- **THEN** writing fails at position 1 or 2 respectively with reason `UNREPRESENTABLE` and no document bytes are written

### Requirement: Streaming array elements
An explicit Java option for `json` SHALL require one top-level array and process its direct elements as records. Nested arrays remain values. Readers SHALL deliver completed elements incrementally and validate the closing bracket and trailing input. Writers SHALL separate elements with commas and write the final bracket only during successful finish.

#### Scenario: Early delivery
- **GIVEN** a stream providing `[{"word":"и"},` and withholding the remaining elements until the first callback returns
- **WHEN** a caller reads in array-element mode
- **THEN** the object reaches the caller before the remaining input is required

#### Scenario: Nested values and empty arrays
- **WHEN** the input is `[1,[2,3],null]` in array-element mode
- **THEN** exactly three records are delivered in order and rewriting produces the same compact array
- **AND** an empty array produces no records and finishing an empty session writes `[]`

#### Scenario: Invalid outer structure
- **WHEN** the input is a non-array root, has a missing closing bracket or contains data after the array
- **THEN** the operation fails and earlier complete elements may already have been delivered

### Requirement: JSON Lines framing
The `jsonl` reader SHALL accept one complete JSON value per LF or CRLF terminated line and an optional unterminated final line. Reject blank lines, bare CR separators and multiple values on a line. Each writer acceptance SHALL emit one compact value and LF. JSON array mode settings SHALL have no effect on JSON Lines.

#### Scenario: Mixed value types
- **WHEN** three lines contain an object, `null` and an array, with the final line unterminated
- **THEN** the reader delivers three records and the writer emits three LF-terminated lines, preserving the array as a single record

#### Scenario: Empty stream and blank line
- **WHEN** the input or output sequence is empty
- **THEN** there are no records or output bytes
- **AND** a whitespace-only line following a valid first line fails at record 2 without delivery of subsequent lines

### Requirement: Bounded processing
Handlers SHALL enforce positive configurable limits of 8388608 UTF-8 bytes and 128 nested objects or arrays per record by default. Count encoded syntax and escapes. Exclude line terminators and the outer array framing in element mode. Limit number tokens to 512 ASCII characters. Sequence processing SHALL use memory independent of total record count.

#### Scenario: Byte and depth boundaries
- **WHEN** the byte limit is four and the depth limit is one
- **THEN** `"и"` and `[0]` fit, `"ии"` exceeds the byte limit and `[[]]` exceeds the depth limit
- **AND** the same bounds apply to individual elements inside the optional outer array

#### Scenario: Excess before completion
- **WHEN** a JSON Lines record without a terminator grows beyond its byte budget
- **THEN** the reader fails without waiting for EOF or accumulating the remaining input

#### Scenario: Number length
- **WHEN** a valid 512-digit positive integer and then a 513-digit integer occur on successive lines under default limits
- **THEN** the first is preserved and the second fails with reason `LIMIT`

### Requirement: Pipeline ownership and failures
Both formats SHALL support existing iterable and streaming writer contracts with equal results. Preserve original stream and callback failures. Codec errors SHALL use the format ID, one-based record position and reason without including payload data. Reset input numbering per payload and count output across the session. Leave caller streams open and final stream flushing to the caller.

#### Scenario: Multiple archive members
- **WHEN** one pipeline reads selected gzipped JSON Lines members containing repeated Bulgarian records and writes JSON in array-element mode
- **THEN** one array contains all emitted records in visitation order, including duplicates, with a single closing bracket after traversal succeeds

#### Scenario: Failure after output
- **WHEN** a later member fails during decoding or archive validation after an earlier array element was written
- **THEN** the error reaches the caller, cleanup adds no closing bracket and previously written bytes may remain

#### Scenario: Independent error positions
- **WHEN** a second payload starts with malformed JSON Lines after earlier valid output
- **THEN** the input error identifies `jsonl` record 1 of that payload
- **AND** a writer limit failure on its third emission instead identifies output record 3

#### Scenario: Borrowed streams
- **WHEN** a callback or destination raises an I/O exception
- **THEN** the original exception propagates, processing stops and the supplied streams remain open
