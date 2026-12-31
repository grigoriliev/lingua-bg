# extraction-provenance Specification

## Purpose

Let Java callers trace a local extraction back to its source bytes and processing settings, reconcile input and output records, and identify incomplete results without adding metadata to linguistic data.

## Requirements

### Requirement: Opt-in extraction
An extraction SHALL process one stable local source with one built-in reader, a synchronous per-input transformation and one built-in session writer. It SHALL write data and a separate report to distinct caller-owned streams, preserve the existing traversal, codec and pipeline semantics and keep memory independent of total record count.

#### Scenario: Equivalent data
- **WHEN** a caller runs the same selected TSV-to-CSV transformation with and without reporting
- **THEN** the successful data bytes, order, duplicate rows and original Unicode values match
- **AND** neither supplied stream is flushed or closed by the extraction

#### Scenario: Invalid request
- **WHEN** the two stream arguments are the same instance or an input format or writer is unavailable
- **THEN** the call fails before reading the source or writing either stream

#### Scenario: Incremental operation
- **WHEN** a generated record sequence larger than the available heap is processed in record mode with discarding destinations
- **THEN** reporting completes without retaining all payloads, records or links in memory

### Requirement: Versioned run report
The report SHALL be UTF-8 JSON Lines with one LF-terminated object per event, a common schema version of 1, a run ID and consecutive sequence numbers starting at 1. A run starts with `start`, emits `source` after fingerprinting and ends with exactly one `success` or `failure` if reporting remains possible. Only record mode adds `payload` and `record` events.

#### Scenario: Successful empty run
- **WHEN** an empty plain text file is transferred to JSON Lines in summary mode
- **THEN** the report contains exactly `start`, `source` and `success`, identifies one selected payload and reports zero decoded and accepted records

#### Scenario: No usable source
- **WHEN** the source cannot be opened after the start event was written
- **THEN** the report ends in failure with no invented source digest and no data records

#### Scenario: Incomplete evidence
- **WHEN** a report is truncated, lacks a terminal event, mixes run IDs, has a sequence gap or contains events after a terminal event
- **THEN** it cannot be treated as a completed run even if a data file exists

### Requirement: Declared and observed metadata
The start event SHALL distinguish supplied resource, release, rights, transform and revision references from runtime observations. It SHALL identify the reader, writer, UTF-8 encoding, effective options, trace mode, runtime version, UTC start time and a reproducible configuration SHA-256. Unknown optional metadata SHALL remain explicit JSON nulls. Terminal events SHALL carry UTC end time and totals.

#### Scenario: Repeatability
- **WHEN** two attempts on the same bytes and settings have different run IDs and start times
- **THEN** their configuration and source digests agree
- **AND** changing a selected member, codec setting or declared transform revision changes the configuration digest

#### Scenario: Unknown information
- **WHEN** a release, rights reference or software revision is unavailable
- **THEN** the corresponding value is null and no approval, inferred licence or fabricated version is recorded

### Requirement: Byte identity
The source event SHALL give the byte length and lowercase hexadecimal SHA-256 of the entire original file before traversal. Detected source changes SHALL fail the extraction. Only successful runs SHALL report the final output length and SHA-256, covering all data bytes submitted to the destination including framing and excluding the report.

#### Scenario: Compressed input and framed output
- **WHEN** a ZIP member is selected and written as a JSON array
- **THEN** the source hash matches an independent digest of the complete ZIP including unselected members
- **AND** the output hash matches the exact supplied bytes including the closing bracket

#### Scenario: Delayed output
- **WHEN** a JSON document writer accepts one value but a later member fails before finish
- **THEN** the accepted count can be one even though zero document bytes were written
- **AND** the failure event contains no complete output hash or final length

#### Scenario: Changed file
- **WHEN** the root file size or modification time changes between fingerprinting and the end of traversal
- **THEN** the operation fails before successful writer finalization

### Requirement: Record lineage
In record mode each selected payload SHALL emit its one-based visit number and ordered container layers with archive entry positions. Each completed input SHALL emit its one-based logical record position within that payload and its contiguous range of accepted session outputs. Position numbering SHALL preserve duplicates, use the reader's logical boundaries and restart only for input at each payload.

#### Scenario: Repeated member names
- **WHEN** exact selection matches identically named entries at TAR positions 1 and 3, each wrapping gzip content
- **THEN** two distinct payload events show the respective TAR positions and gzip layers
- **AND** the first input in each has position 1 while the output sequence continues across both

#### Scenario: Filter and expansion
- **WHEN** three inputs yield zero, two and one successful emissions respectively
- **THEN** the record events have `(firstOutput, outputCount)` values `(null,0)`, `(1,2)` and `(3,1)`
- **AND** the terminal totals are three decoded, three completed, one filtered and three accepted

#### Scenario: Logical boundaries
- **WHEN** a CSV row spans two physical lines or a JSON array is read in element mode
- **THEN** the CSV row gets one position and each direct array element gets a separate position

### Requirement: Reconciled progress
Count payloads entered, inputs decoded at callback entry, inputs completed on normal transform return, completed inputs with zero emissions as filtered and outputs accepted on successful writer acceptance. Failed attempts SHALL retain partial counts. Invalid records SHALL stop the run and remain distinguishable from filters. No count SHALL imply how much unread data remained.

#### Scenario: Failure within an expansion
- **WHEN** the first input emits one accepted output and the writer rejects the next emission
- **THEN** the failure shows one decoded, zero completed, zero filtered and one accepted
- **AND** record mode links that partial range to input 1 and identifies attempted output 2 without emitting a completed record event

#### Scenario: Invalid second payload
- **WHEN** a reader rejects the first record of the second selected payload
- **THEN** the failure identifies the read stage and codec reason, excludes that record from decoded and filtered totals and stops before later members
- **AND** record mode identifies payload 2 and local input 1

### Requirement: Restricted diagnostics
Both modes SHALL omit raw records, root paths, member and selector names, arbitrary exception messages and stack traces. Summary mode SHALL omit individual payload and record locations. Failures SHALL use bounded stage and reason codes. Record mode SHALL include only known positions and avoid attributing traversal errors to a previously completed member.

#### Scenario: Sensitive details
- **WHEN** a fixture places distinct sentinel strings in the root path, archive name, selected member name, payload and thrown exception
- **THEN** none appears in the report, including on failure
- **AND** summary mode includes no per-input links or member positions

#### Scenario: Late traversal failure
- **WHEN** a filtered member fails validation after the last selected payload returned
- **THEN** the report attributes failure to traversal without reusing the last input position and no success trailer is added to data

### Requirement: Failure and completion boundary
The runner SHALL report success only after traversal, writer finish and writer cleanup succeed. Processing exceptions SHALL propagate unchanged. If failure reporting also fails, preserve the original error with the secondary error suppressed. Failure of the report destination SHALL fail the call without retries or further writes to the damaged report.

#### Scenario: Broken report during traversal
- **WHEN** the report destination fails while recording a completed input
- **THEN** no further input is processed, the data session is abandoned and the report exception reaches the caller

#### Scenario: Failed terminal write
- **WHEN** writing the success event fails after the data writer has finished
- **THEN** the call fails despite the completed data stream and no second terminal event is attempted

#### Scenario: Two failures
- **WHEN** a transform fails and the report destination then fails during the failure event
- **THEN** the original transform exception reaches the caller with the distinct report exception suppressed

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

### Requirement: XML codec identity

Version 1 settings for XML SHALL encode `format` equal to `xml`, `encoding` equal to `UTF-8`, `maxRecordBytes` and `maxDepth`, in order. Append `recordPathSha256` for readers or `wrapperSha256` for writers. Use null for document defaults. Otherwise hash the compact built-in UTF-8 JSON array of expanded path names or the single JSON string naming the wrapper, without LF. Exclude all unrelated codec options.

#### Scenario: Equivalent selection
- **WHEN** two sources differ only in the prefixes bound to the same namespace and use the same XML settings and mapping
- **THEN** configuration and mapping digests agree while the original byte fingerprints differ
- **AND** the report omits source names, raw selection steps, attribute values, namespace URIs and parser messages

#### Scenario: Separate configuration and projection
- **WHEN** only the XML record path, output wrapper or an effective XML limit changes
- **THEN** the configuration digest changes independently of the mapping digest
- **AND** changing a field from `path` to `texts` changes the projection digest using the existing ordered selector encoding and effective `header` false

#### Scenario: Preserve previous callers
- **WHEN** a caller uses the existing extraction entry point with default XML codecs
- **THEN** it observes the same data and settings as explicit XML document defaults
- **AND** the earlier eight formats preserve their previous effective settings and digests

### Requirement: XML record lineage

Count only delivered XML records as decoded inputs. Unmatched elements, character events, comments and document framing SHALL never count as filters or callbacks. Input positions SHALL restart per payload and count selected records from one. Accepted output positions span the writer session. Wrapper tags SHALL contribute to the output byte identity without adding accepted records.

#### Scenario: Per-member records
- **WHEN** three selected members yield two, zero and one matching elements respectively and all are projected in record mode
- **THEN** input positions are 1 and 2 in payload 1 and 1 in payload 3 with output positions 1 through 3
- **AND** totals are three payloads, three decoded, three completed, zero filtered and three accepted

#### Scenario: Invalid trailing XML
- **WHEN** malformed markup follows two completed matches in a payload
- **THEN** the report ends in failure at `READ` with `SYNTAX` and preserves those two completions without counting another input
- **AND** only record mode identifies prospective input 3 and neither mode assigns a successful output identity

#### Scenario: Mapping and output failures
- **WHEN** a selected record lacks a key required by a field path
- **THEN** the failure is `TRANSFORM` with `IO` and the input is decoded but incomplete
- **AND** an oversized JSON Lines projection instead fails at `WRITE` with `LIMIT`, and an empty unwrapped XML output fails at `FINISH` with `UNREPRESENTABLE`

#### Scenario: Wrapped zero-output identity
- **WHEN** no records are accepted and the XML output session with wrapper `records` finishes successfully
- **THEN** the accepted count remains zero and the output size and digest cover exactly `<records></records>`

### Requirement: RDF codec identity

Version 1 settings for RDF SHALL encode `format` equal to `ttl`, `nt` or `nq`, `encoding` equal to `UTF-8` and effective `maxRecordBytes` in order. Only Turtle readers SHALL append `baseIriSha256`, null if omitted or lowercase hexadecimal SHA-256 of the compact built-in JSON string for the supplied absolute base in UTF-8 without LF. Exclude unrelated options. Keep existing projection digest rules with effective `header` false.

#### Scenario: Configured and source bases
- **WHEN** only the supplied Turtle base changes
- **THEN** the configuration digest changes while the projection digest and source fingerprint stay unchanged
- **AND** changing only an in-document base changes the original source fingerprint without changing configured settings

#### Scenario: Stable existing settings
- **WHEN** two extractions differ only in unused text, XML or JSON settings for an RDF codec
- **THEN** the effective RDF settings and configuration digest agree
- **AND** the existing nine formats retain their previous configuration encodings and digests

### Requirement: RDF statement lineage

Count one decoded input per completed statement delivered to the transform. Input positions SHALL restart per payload. Session output positions SHALL count all writer acceptances across payloads. Prefix and base changes, whitespace and comments SHALL never count as inputs or filters. Neither report mode SHALL include raw RDF terms, graph names, blank labels, configured base text or parser messages.

#### Scenario: Prefixes and duplicate statements
- **WHEN** two selected members yield three and one statements respectively, including duplicates, under a record-mode profile
- **THEN** input positions are 1, 2, 3 and 1 and accepted outputs are numbered 1 through 4
- **AND** totals are two payloads, four decoded, four completed, zero filtered and four accepted, with the same totals and no positions in summary mode

#### Scenario: Late syntax failure
- **WHEN** malformed syntax follows two completed statements in the same payload
- **THEN** the report ends at `READ` with `SYNTAX`, no successful output identity and no third decoded record
- **AND** only record mode identifies prospective input 3 regardless of the physical line number

#### Scenario: Distinguish mapping and writing
- **WHEN** a projected path fails on an otherwise valid RDF statement
- **THEN** the input counts as decoded but incomplete and fails at `TRANSFORM` with `IO`
- **AND** direct Java transfer of a named quad into a triple-only writer instead fails at `WRITE` with `UNREPRESENTABLE` before accepting the rejected output

#### Scenario: Output fingerprint
- **WHEN** a Java extraction writes three N-Quads statements successfully
- **THEN** the final byte count and digest cover the exact UTF-8 output including blank-node labels and all three LF terminators
- **AND** the source fingerprint still covers the entire original file including any skipped archive members
