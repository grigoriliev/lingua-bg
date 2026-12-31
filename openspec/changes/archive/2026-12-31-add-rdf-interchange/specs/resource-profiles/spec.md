# Resource profiles

## MODIFIED Requirements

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

## ADDED Requirements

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
