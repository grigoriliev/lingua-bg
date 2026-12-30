# Resource profiles

## MODIFIED Requirements

### Requirement: Explicit traversal and reader settings

The profile SHALL require exactly one case-sensitive input format from `hunspell-dic`, `hunspell-aff`, `conllu`, `text`, `csv`, `tsv`, `json`, `jsonl`. It SHALL inherit built-in defaults, permit only applicable reader options and allow only positive integer limits up to the corresponding default. Optional `container` accepts `outer`, `members`, `maxDepth`, `maxEntries` and `maxBytes` under existing traversal semantics. The writer SHALL always use the default JSON Lines options.

#### Scenario: Nested selection
- **WHEN** `members` is `["data.tar","lex.tsv"]` and the input contains duplicate matches
- **THEN** every exact match is processed in traversal order with no deduplication
- **AND** skipped entries still count against traversal limits and a nonempty selector with no match fails

#### Scenario: Applicable options
- **WHEN** a profile specifies `maxRecordBytes` for any reader, `stripInitialBom` for Hunspell, CoNLL-U, text or delimited input, `maxFields` or `header` for CSV or TSV, `maxDepth` for JSON or JSON Lines, or `mode` for JSON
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

## ADDED Requirements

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
