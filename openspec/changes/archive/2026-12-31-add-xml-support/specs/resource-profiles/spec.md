# Resource profiles

## MODIFIED Requirements

### Requirement: Explicit traversal and reader settings

The profile SHALL require exactly one case-sensitive input format from `hunspell-dic`, `hunspell-aff`, `conllu`, `text`, `csv`, `tsv`, `json`, `jsonl`, `xml`. It SHALL inherit built-in defaults, permit only applicable reader options and allow only positive integer limits up to the corresponding default. Optional `container` accepts `outer`, `members`, `maxDepth`, `maxEntries` and `maxBytes` under existing traversal semantics. The writer SHALL always use the default JSON Lines options.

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

## ADDED Requirements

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
