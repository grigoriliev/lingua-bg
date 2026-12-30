# Resource profiles

## MODIFIED Requirements

### Requirement: Explicit traversal and reader settings

The profile SHALL require exactly one case-sensitive input format from `conllu`, `text`, `csv`, `tsv`, `json`, `jsonl`. It SHALL inherit built-in defaults, permit only applicable reader options and allow only positive integer limits up to the corresponding default. Optional `container` accepts `outer`, `members`, `maxDepth`, `maxEntries` and `maxBytes` under existing traversal semantics. The writer SHALL always use the default JSON Lines options.

#### Scenario: Nested selection
- **WHEN** `members` is `["data.tar","lex.tsv"]` and the input contains duplicate matches
- **THEN** every exact match is processed in traversal order with no deduplication
- **AND** skipped entries still count against traversal limits and a nonempty selector with no match fails

#### Scenario: Applicable options
- **WHEN** a profile specifies `maxRecordBytes` for any reader, `stripInitialBom` for CoNLL-U, text or delimited input, `maxFields` or `header` for CSV or TSV, `maxDepth` for JSON or JSON Lines, or `mode` for JSON
- **THEN** those options govern every selected payload
- **AND** misplaced options, unknown modes, zero, fractional or excessive limits fail at load time

#### Scenario: Sentence reader settings
- **WHEN** a version 1 profile specifies `"format":"conllu"`
- **THEN** only `maxRecordBytes` and `stripInitialBom` are optional reader settings, defaulting to 8388608 and false
- **AND** supplying `header`, `maxFields`, `mode` or `maxDepth` on this reader fails at profile load time

## ADDED Requirements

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
