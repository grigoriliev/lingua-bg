# resource-profiles Specification

## Purpose

Resource profiles let curators specify repeatable field selection for local linguistic resources and produce ordered JSON Lines records without writing a custom transform.

## Requirements

### Requirement: Closed versioned profile

The Java loader SHALL accept one strict UTF-8 JSON object without BOM, at most 1 MiB including whitespace and 32 container levels deep. Version 1 requires integer `schemaVersion` 1, label strings `id` and `version`, `resource` with required `id` and optional `release`, `sourceRef`, `rightsRef`, an `input` object and a nonempty ordered `fields` array. Only `container` is optional at the root. All declaration labels SHALL follow the extraction label syntax.

#### Scenario: Load a reusable mapping
- **WHEN** a caller loads `{"schemaVersion":1,"id":"lines","version":"1","resource":{"id":"demo"},"input":{"format":"text"},"fields":[{"target":"form","line":true}]}`
- **THEN** the result is an immutable profile usable across independent runs with different source and destination arguments
- **AND** the caller retains ownership of the profile stream

#### Scenario: Reject ambiguous or unsupported configuration
- **WHEN** the document has invalid encoding, excessive size or depth, trailing content, duplicate decoded keys, an unknown property at any level, a missing required field, explicit null, an invalid type, an invalid label or an unsupported version
- **THEN** loading fails before opening the resource or writing data or provenance
- **AND** the diagnostic identifies a bounded error category without echoing supplied content

#### Scenario: No execution privileges in profile data
- **WHEN** a profile attempts to supply a source path, URL to fetch, destination, report mode, script, import or plugin
- **THEN** loading fails and no referenced resource is accessed

### Requirement: Explicit traversal and reader settings

Profiles SHALL select one case-sensitive input format from `hunspell-dic`, `hunspell-aff`, `conllu`, `text`, `csv`, `tsv`, `json`, `jsonl`, `xml`, `ttl`, `nt`, `nq`. Inherit built-in defaults and allow only applicable settings and positive integer limits up to those defaults. Optional `container` accepts `outer`, `members`, `maxDepth`, `maxEntries` and `maxBytes` under existing traversal semantics. The writer SHALL always use the default JSON Lines options.

#### Scenario: Nested selection
- **WHEN** `members` is `["data.tar","lex.tsv"]` and the input contains duplicate matches
- **THEN** every exact match is processed in traversal order with no deduplication
- **AND** skipped entries still count against traversal limits and a nonempty selector with no match fails

#### Scenario: Applicable options
- **WHEN** a profile specifies `maxRecordBytes` for any reader, `stripInitialBom` for Hunspell, CoNLL-U, text or delimited input, `maxFields` or `header` for CSV or TSV, `maxDepth` for JSON, JSON Lines or XML, or `mode` for JSON
- **THEN** those options govern every selected payload
- **AND** misplaced options, unknown modes, zero, fractional or excessive limits fail at load time

#### Scenario: Sentence reader settings
- **WHEN** a version 1 profile specifies `"format":"conllu"`
- **THEN** only `maxRecordBytes` and `stripInitialBom` are optional reader settings, defaulting to 8388608 and false
- **AND** supplying `header`, `maxFields`, `mode` or `maxDepth` on this reader fails at profile load time

#### Scenario: Explicit Hunspell role
- **WHEN** a version 1 profile specifies `hunspell-dic` or `hunspell-aff`
- **THEN** only `maxRecordBytes` and `stripInitialBom` are optional reader settings, defaulting to 8388608 and false
- **AND** profile loading rejects a companion path, charset override, flag mode, `header`, `maxFields`, `mode` or `maxDepth` on this reader

#### Scenario: XML reader settings
- **WHEN** a version 1 profile specifies `"format":"xml"`
- **THEN** only `recordPath`, `maxRecordBytes` and `maxDepth` are optional reader settings, defaulting to whole document, 8388608 and 64 respectively
- **AND** supplying `header`, `maxFields`, `mode`, `stripInitialBom`, writer settings, parser features or a charset override fails at load time

#### Scenario: Explicit RDF syntax
- **WHEN** a version 1 profile selects `ttl`, `nt` or `nq`
- **THEN** the optional reader limit is `maxRecordBytes` defaulting to 8388608 and only `ttl` additionally accepts an optional absolute string `baseIri`
- **AND** a relative or invalid base, a base on either line syntax, a query, endpoint, format inference, charset override or any unrelated reader setting fails validation before source access

### Requirement: Ordered field projection

Each field SHALL specify a unique nonblank string `target` and exactly one selector appropriate to the input. Each data record SHALL yield one LF-terminated JSON object in field order using the built-in JSON Lines writer. Values SHALL retain their decoded content without trimming, normalization, type inference or deduplication. An unresolved selector SHALL fail the run before emission of that record.

#### Scenario: Literal lines
- **WHEN** a text profile selects `line: true` for target `form` and reads a line containing ` ѝ ` followed by an empty line
- **THEN** the output contains `{"form":" ѝ "}` followed by `{"form":""}` on separate lines

#### Scenario: Positional columns
- **WHEN** a CSV or TSV profile omits `header` or sets it to false and selects one-based `index` 2 then 1 from the CSV record `001,""`
- **THEN** the first record produces an object with the empty string followed by the string `001`
- **AND** unused columns are ignored and a row missing a requested column fails

#### Scenario: Invalid fields
- **WHEN** a target repeats, a selector is missing or combined, `line` is false, a positional index is zero, a named column is used without a header, or a selector belongs to another format
- **THEN** the loader rejects the entire profile

### Requirement: Independent delimited headers

For CSV or TSV with `header: true`, the first logical row of each selected payload SHALL supply unique nonempty column names. Each field SHALL select a nonempty string `column` by exact decoded name. The runner SHALL validate every selection against that header and omit the header from data output.

#### Scenario: Reordered columns in duplicate archive members
- **WHEN** two selected members with the same name have respective headers `word,pos` and `pos,word`
- **THEN** selecting `word` reads column one in the first member and column two in the second
- **AND** each member contributes only its data rows in order

#### Scenario: Header-only and empty payloads
- **WHEN** a selected payload consists solely of a valid header satisfying all selectors
- **THEN** it succeeds with zero output
- **AND** a payload with no header row, duplicate or empty names, or a missing selected name fails even if there are no data rows

### Requirement: Typed JSON selections

JSON and JSON Lines fields SHALL use `path`, an ordered array of exact string object keys and zero-based nonnegative integer array indices. An empty path selects the entire value. Selected values SHALL preserve JSON types, object order and number spelling. Missing keys, out-of-range indices and incompatible traversal SHALL fail.

#### Scenario: Default JSON document
- **WHEN** input `[{"n":1.00},null]` is read as `json` with no mode and projected using `{"target":"items","path":[]}`
- **THEN** exactly one output record contains `{"items":[{"n":1.00},null]}`

#### Scenario: Stream array elements explicitly
- **WHEN** `json` uses `mode: "ARRAY_ELEMENTS"`
- **THEN** paths apply independently to direct array elements, an empty array produces no records and a non-array root fails

#### Scenario: Preserve explicit null
- **WHEN** a JSON Lines profile selects `["forms",0,"0"]` from `{"forms":[{"0":null}]}`
- **THEN** the output field has JSON null
- **AND** a following line containing `{"forms":[]}` fails without substituting null or skipping the record

### Requirement: Streaming Java execution

The Java API SHALL run a validated profile on one local source with distinct borrowed data and report streams and return the extraction summary on success. It SHALL preserve extraction ownership, bounds and first-failure behavior, use fresh per-run state and retain no collection proportional to the number of records. Report mode SHALL default to summary with explicit caller opt-in for records.

#### Scenario: Independent concurrent runs
- **WHEN** two callers reuse a profile concurrently with different inputs, header orders and destinations
- **THEN** mappings, counts, run identities and output are independent
- **AND** neither destination is flushed or closed by the runner

#### Scenario: Late error
- **WHEN** mapping, reading, traversal, writing or reporting fails after earlier successful records
- **THEN** processing stops and the failure reaches the caller under the extraction failure rules
- **AND** any already written data is partial and unusable as a successful result

### Requirement: Local extraction command

The packaged CLI SHALL accept `extract --profile PROFILE --input INPUT --output DATA --report REPORT [--records]` with each option at most once in any order. It SHALL use the same profile loader and runner as Java, require local files and fresh distinct destinations, and publish data only after successful extraction and closure of both streams. It SHALL never overwrite an existing destination.

#### Scenario: Successful extraction
- **WHEN** a valid command extracts a resource
- **THEN** the process exits 0 with empty standard output and error, a JSON Lines data file and a separate summary report
- **AND** supplying `--records` enables record detail without changing the data

#### Scenario: Invalid invocation or profile
- **WHEN** an option is missing, repeated or unknown, an operand is extra, destinations alias one another or a source, or the profile fails validation
- **THEN** exit status is 2 with no output files created or changed

#### Scenario: Operational failure
- **WHEN** a file is inaccessible, an unrelated destination already exists, or execution, closure or publication fails
- **THEN** exit status is 1, existing files remain untouched and the command publishes no new data result
- **AND** any report created by this invocation is retained for diagnosis and cannot establish success on its own

#### Scenario: Safe diagnostics
- **WHEN** the command fails
- **THEN** standard output stays empty and standard error gives a bounded diagnostic without paths, member names, field values, exception text or stack traces

### Requirement: CoNLL-U sentence projection

Java and CLI profile runs SHALL apply the existing `path` selector to each CoNLL-U sentence and emit one ordered JSON Lines object per sentence. The source object SHALL contain `comments` then `rows`. Comments are exact strings including `#`. Rows are objects with string members `ID`, `FORM`, `LEMMA`, `UPOS`, `XPOS`, `FEATS`, `HEAD`, `DEPREL`, `DEPS`, `MISC` in that order. Both arrays preserve encounter order.

#### Scenario: Preserve the sentence
- **WHEN** a field specifies `{"target":"sentence","path":[]}` and the input contains an initial empty node, a multiword token and two words
- **THEN** a single object contains all four rows under `sentence.rows` with identifiers such as `"0.1"` and `"1-2"` kept as strings
- **AND** a sentence without comments has `"comments":[]` and unspecified annotations remain `"_"`

#### Scenario: Select a specific row
- **WHEN** a profile selects `["rows",0,"FORM"]` followed by `["comments"]` under targets `first` and `notes` for a comment-free sentence beginning with the form `език`
- **THEN** both Java and `extract` emit `{"first":"език","notes":[]}` followed by LF
- **AND** row indices count every row kind from zero

#### Scenario: Reject invalid or missing selections
- **WHEN** a CoNLL-U field specifies a selector other than `path` or an invalid path step
- **THEN** the loader rejects the profile before extraction
- **AND** a well-formed path naming an absent key, an out-of-range index or an incompatible intermediate value fails at mapping time without emitting that sentence

#### Scenario: Extract archive members
- **WHEN** two matching members each contain one sentence and the same profile runs in summary and record modes
- **THEN** each run yields two objects in traversal order with no joined or repeated metadata across members
- **AND** a later malformed sentence causes CLI status 1 without publishing a data file, following existing report retention rules

### Requirement: Independent Hunspell projections

Java and CLI runs SHALL apply the existing `path` selector to the chosen Hunspell role. Use one JSON Lines object per entry or directive, including class headers and rules. Filter dictionary count records, blank records and full-line affix comments before path evaluation. Keep target order and explicit nulls. The empty path selects the entire source view.

#### Scenario: Two resources in one archive
- **WHEN** one run selects `bg.dic` and a second run selects `bg.aff` in the same archive with their respective profiles
- **THEN** each output contains only records from the selected role, with the same data through Java and `extract`
- **AND** neither run selects a sibling automatically or combines its records with the selected member

#### Scenario: Repeated members and layout
- **WHEN** two matching dictionary members each have their own count, one blank and two entries
- **THEN** four objects are emitted in traversal order without deduplicating repeated words
- **AND** a count-only dictionary or comment-only affix file produces a successful empty data stream

#### Scenario: Invalid selection
- **WHEN** a profile uses a selector other than `path` or an invalid path step
- **THEN** loading fails before extraction
- **AND** a well-formed path naming an absent key fails during mapping, while selecting an existing nullable field yields JSON null when unspecified

### Requirement: Dictionary entry view

Every dictionary entry view SHALL expose `raw`, `word`, `flags` and `morphology` in that order. Values are strings except that missing flags or morphology SHALL be JSON null. Preserve escape spelling in `raw` and use the decoded spelling in `word`.

#### Scenario: Lexical fields
- **WHEN** fields select `["word"]`, `["flags"]` and `["morphology"]` under targets `form`, `flags` and `analysis` from `а\/б/12`
- **THEN** the line is `{"form":"а/б","flags":"12","analysis":null}` followed by LF
- **AND** a second entry without flags yields null for `flags` without carrying over the previous value

### Requirement: Affix directive view

Every affix view SHALL expose `raw`, `kind`, `directive`, `arguments`, `flag`, `crossProduct`, `count`, `strip`, `add`, `condition`, `morphology` in that order. Use string values and explicit null for absent or inapplicable fields. Use kinds `directive`, `class` and `rule`. Keep `arguments` for all three kinds, including the complete original rule arguments.

#### Scenario: Project heterogeneous directives
- **WHEN** a profile projects `kind`, `directive` and `flag` for `SET UTF-8`, `SFX A Y 1` and `SFX A 0 и/B .`
- **THEN** the three kinds are `directive`, `class` and `rule`, the respective flags are null, `A` and `A`, and the two SFX records remain distinct
- **AND** the full views expose count `"1"` on the class and literal `"0"`, `"и/B"` and `"."` on the rule

#### Scenario: Extension survives
- **WHEN** an unfamiliar directive or alias declaration is projected with an empty path
- **THEN** its exact raw line, name and argument text survive even when no rule fields apply

### Requirement: Namespace-aware record selection

If present, `input.recordPath` SHALL be a nonempty array of expanded names from the root to the selected element, no longer than the effective depth limit. Use an unprefixed local name for no namespace or `{URI}local` for a nonempty namespace URI. Interpret each name literally and case-sensitively. Apply the same naming rules to XML text selections.

#### Scenario: Exact name steps
- **WHEN** `recordPath` is `["{urn:bg}lex","{urn:bg}entry"]` and the input declares `urn:bg` as its default namespace
- **THEN** direct entries in that namespace are selected in order, and a bare `entry` step would match only elements without a namespace

#### Scenario: No query language
- **WHEN** a profile supplies a path string, an empty record path, a numeric step, an invalid local name, a prefix such as `tei:entry`, a wildcard or a predicate
- **THEN** validation fails before source access or destination creation
- **AND** slashes inside a namespace URI remain literal and never trigger lookup

### Requirement: Ordered XML element view

For XML, each field SHALL have exactly one selector, `path` or `texts`. The existing `path` selector SHALL address a recursive object with `name`, `attributes` and `content` in that order. Use expanded names as strings, an object of string attribute values sorted by expanded name in Unicode code point order, and an ordered array of strings and child objects. Preserve empty objects and arrays.

#### Scenario: Project the whole element
- **WHEN** a field `{"target":"node","path":[]}` selects `<w z="2" a="1">а<b/>б</w>`
- **THEN** the output is `{"node":{"name":"w","attributes":{"a":"1","z":"2"},"content":["а",{"name":"b","attributes":{},"content":[]},"б"]}}` followed by LF

#### Scenario: Select a qualified attribute
- **WHEN** a field selects `["attributes","{http://www.w3.org/XML/1998/namespace}id"]` from an element with `xml:id="e01"`
- **THEN** its value is the string `e01`
- **AND** a missing key, incompatible traversal or out-of-range index fails mapping before that record is emitted

### Requirement: Repeated XML text selection

The XML-only `texts` selector SHALL take an array of expanded direct-child names relative to the record. Select all matching elements in document order. Return an array containing each match's descendant text in order, concatenated without separators, trimming or normalization. An empty selector array addresses the record itself. A valid collection selection with no matches yields an empty array.

#### Scenario: Repeated and mixed content
- **WHEN** `{"target":"forms","texts":["form"]}` is applied to `<entry><form>к<b>ни</b>га</form><form/><form>книга</form></entry>`
- **THEN** the result is `{"forms":["книга","","книга"]}` with no extra output records
- **AND** `texts: []` on this record returns `["книгакнига"]` while `texts: ["sense"]` returns `[]`

#### Scenario: Reject ambiguous fields
- **WHEN** a field combines `path` and `texts`, supplies an invalid text step, or uses `texts` with a different input format
- **THEN** profile loading fails before extraction

### Requirement: XML profile execution

Both Java and the local `extract` command SHALL emit one JSON Lines object per delivered XML record and retain existing container selection, writer limits, report ownership and CLI publication rules.

#### Scenario: Multiple archive members
- **WHEN** the same profile selects two members containing two matches and one match respectively
- **THEN** both launch paths produce three identical ordered output lines for the same inputs
- **AND** omitting `recordPath` with whole-element projection yields two lines, one for each complete document

#### Scenario: Late error or no matches
- **WHEN** the XML reader reports an error after an earlier match was projected
- **THEN** the CLI exits 1 with a failure report if writable and no published data file
- **AND** a valid source with no matches instead exits 0 with an empty data file and a success report

### Requirement: Ordered RDF statement view

RDF fields SHALL use the existing `path` selector on an ordered object containing `subject`, `predicate`, `object`, `graph`. The default graph is JSON null. Each present term SHALL be an object with `kind`, `value`, `language`, `datatype` in order. Kinds are `iri`, `blank` and `literal`. Values are strings. Language and datatype are strings or explicit null. Only literals have a datatype. The empty path selects the complete statement.

#### Scenario: Language label
- **WHEN** an input object is `"език"@bg` and a field selects `["object"]`
- **THEN** its value is `{"kind":"literal","value":"език","language":"bg","datatype":"http://www.w3.org/1999/02/22-rdf-syntax-ns#langString"}`
- **AND** `["predicate","value"]` returns the complete predicate IRI without angle brackets

#### Scenario: Preserve lexical and graph distinctions
- **WHEN** an N-Quads statement has a named graph and the typed integer lexical form `001`
- **THEN** the projected object value remains the string `001`, its language is null and its datatype is the absolute datatype IRI
- **AND** selecting `["graph"]` returns a term for the named graph and null for a default-graph statement

#### Scenario: Absent and invalid values
- **WHEN** a field selects `["object","language"]` for an IRI object
- **THEN** the field value is null
- **AND** traversing through a null graph or requesting a missing key fails mapping before that output, while a non-path selector fails at profile load time

### Requirement: RDF statement extraction

Java and CLI profiles SHALL emit exactly one ordered JSON Lines object per decoded RDF statement. Preserve duplicates and graph scope. Blank-node values SHALL be deterministic identifiers scoped to the selected payload visit, unique within the extraction and meaningful only in that output. Retain the existing container, stream, report and CLI publication rules.

#### Scenario: Same label in distinct visits
- **WHEN** two selected members with the same name both use `_:x` as subject and object
- **THEN** projected identifiers agree for repeated references within each member and differ between members
- **AND** the same source and settings give identical data through Java and `extract` in either trace mode

#### Scenario: Multiple statements for one subject
- **WHEN** the same subject occurs in three parser emissions, including a duplicate
- **THEN** the output contains three lines in order with no grouping or vocabulary filtering
- **AND** a valid source containing only declarations yields an empty data file

#### Scenario: Late failure
- **WHEN** a malformed statement follows earlier successful projections
- **THEN** the CLI exits 1 with no published data and retains its separate failure report when writable
- **AND** an invalid profile instead exits 2 without creating either destination
