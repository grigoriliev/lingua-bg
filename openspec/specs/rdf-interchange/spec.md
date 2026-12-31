# rdf-interchange Specification

## Purpose

Exchange ordered RDF statements from linguistic resources while preserving term identity, literal annotations and named graphs across local files and archive members.

## Requirements

### Requirement: Typed RDF statements

The Java API SHALL provide one immutable statement type with subject, predicate, object and optional graph name. Subjects and graph names accept IRIs or blank nodes, predicates require IRIs and objects also allow literals. Absent graph means the default graph. Require absolute IRIs and valid RDF 1.1 term combinations. No RDF library classes SHALL appear in the public contract.

#### Scenario: Term positions
- **WHEN** a caller constructs a literal subject, a blank predicate, a literal graph name or a relative IRI term
- **THEN** construction fails before any output
- **AND** an IRI used as a term remains distinct from a string literal containing the same characters

#### Scenario: Literal fidelity
- **WHEN** input includes a plain string, `"ѝ"@BG` and the lexical form `001` typed as an XML Schema integer
- **THEN** the string has datatype `http://www.w3.org/2001/XMLSchema#string`, the language literal has tag `bg` and datatype `http://www.w3.org/1999/02/22-rdf-syntax-ns#langString`, and the integer retains `001`
- **AND** no numeric conversion, Unicode normalization, trimming or datatype inference changes the decoded lexical form

### Requirement: Statement stream boundaries

The `ttl`, `nt` and `nq` readers SHALL parse the explicitly selected RDF 1.1 syntax and deliver each completed triple or quad synchronously in parser encounter order, preserving duplicate occurrences. Comments, whitespace, prefix declarations and base directives yield no records. No model, inference, subject grouping, sorting or deduplication SHALL alter the stream.

#### Scenario: Turtle abbreviation
- **WHEN** a Turtle document declares a prefix and uses comma and semicolon abbreviation for three assertions, two identical
- **THEN** three records are delivered with expanded IRIs in occurrence order and no record for the prefix
- **AND** collections and anonymous property lists contribute their expanded statements, including linking triples

#### Scenario: Line syntaxes
- **WHEN** an N-Triples or N-Quads payload contains blank lines, comments and two valid statement lines with the final line unterminated
- **THEN** two statements are delivered
- **AND** two statements on one line, Turtle abbreviations or a statement split across lines fail with `SYNTAX`

#### Scenario: Empty and unsupported input
- **WHEN** any supported reader receives an empty or comment-only document
- **THEN** the read succeeds with zero records
- **AND** quoted triple terms, directional language strings and other unsupported RDF extensions fail without silently discarding annotations

### Requirement: Explicit graph preservation

N-Quads SHALL support both unnamed and named graphs, including blank graph names. A graph position present in the input SHALL remain named even if its IRI matches a parser's internal default-graph identifier. N-Triples and Turtle readers SHALL produce only default-graph statements. Their writers SHALL reject a named graph before emitting any bytes for that statement.

#### Scenario: Identical assertions in different graphs
- **WHEN** the same subject, predicate and object occur once without a graph and once in each of two named graphs in N-Quads
- **THEN** all three occurrences and graph identities survive an N-Quads round trip
- **AND** writing this sequence to `nt` or `ttl` fails at output 2 with `UNREPRESENTABLE` after the first complete statement

#### Scenario: Wrong source syntax
- **WHEN** an N-Triples reader encounters a fourth graph term or a Turtle reader encounters a TriG graph block
- **THEN** it reports `SYNTAX` and never projects the named assertion into the default graph

### Requirement: Local IRI resolution

Turtle SHALL resolve relative references only against an explicit absolute caller base or an effective in-document base. In-document base changes apply from their position. Reject unresolved relative references and undefined prefixes. N-Triples and N-Quads require absolute IRIs. No format SHALL infer a base from a filename, working directory or member name, dereference an IRI, fetch a vocabulary or open another source.

#### Scenario: Caller and document bases
- **WHEN** Turtle starts with base option `https://example.org/bg/` and uses `<word>` before and after the directive `@base <v2/> .`
- **THEN** the resolved IRIs are `https://example.org/bg/word` and `https://example.org/bg/v2/word` respectively
- **AND** changing only the source path does not change those values

#### Scenario: Independent payloads
- **WHEN** one selected member defines prefixes and a base and the next member uses them without declaring them or receiving an applicable caller base
- **THEN** the second read fails with `SYNTAX` and no declarations leak across payloads

### Requirement: Blank-node scope

Each read SHALL allocate a fresh document scope. Repeated blank labels within a document SHALL refer to the same node across all positions and graphs. Distinct labels and anonymous nodes SHALL stay distinct. Equal source labels in separate reads SHALL denote different nodes, including repeated visits to the same member. Writers SHALL preserve these relationships across the entire session.

#### Scenario: Shared and separate identities
- **WHEN** two matching archive members each use `_:x` several times and one writer receives both streams
- **THEN** all references within each member agree, the two members remain distinct and a reread preserves those relationships up to blank-node renaming

#### Scenario: Anonymous allocation
- **WHEN** Turtle uses two empty property lists and an explicit blank label resembling an allocated identifier
- **THEN** three distinct blank nodes survive
- **AND** repeating the same ordered extraction with the same settings yields identical data bytes without random or path-derived identifiers

### Requirement: Bounded processing and diagnostics

Both directions SHALL enforce a positive `maxRecordBytes` defaulting to 8388608 on the expanded statement's deterministic UTF-8 line excluding LF. Readers SHALL additionally bound individual input lines for `nt` and `nq`, Turtle tokens, nesting and prefix state. Keep memory independent of total statement count. Codec errors SHALL expose only the format, one-based attempted statement number and bounded reason through `RecordFormatException`.

#### Scenario: Independent budgets
- **WHEN** a statement fits its byte budget exactly
- **THEN** it succeeds, and one byte less fails with `LIMIT` before delivery or emission
- **AND** an abbreviation whose expanded statement exceeds the budget fails even when the source token is short

#### Scenario: Parser state bounds
- **WHEN** a source line in a line syntax or a Turtle token including a comment exceeds 8388608 encoded bytes, Turtle collection or property-list nesting exceeds 64 levels, the resolved Turtle base exceeds 8388608 UTF-8 bytes, or Turtle prefix declarations exceed 4096 occurrences or 8388608 cumulative UTF-8 bytes of prefix names and expanded namespace IRIs
- **THEN** the reader fails with `LIMIT` before retaining unbounded data
- **AND** many individually bounded statements can exceed the byte budget in aggregate

#### Scenario: Bad input after progress
- **WHEN** two callbacks complete before malformed syntax occurs
- **THEN** the reader reports `SYNTAX` at input 3 even when the failure is on a different physical line
- **AND** invalid UTF-8 gives `ENCODING` and no raw source, base, term, library log or parser exception text is emitted as a diagnostic

### Requirement: Deterministic streaming writers

All three formats SHALL support single-pass iterable and session output. Write UTF-8 without a BOM, one validated statement followed by LF per acceptance. Use full IRIs and escaped terms. Turtle output SHALL use the N-Triples-compatible subset. Preserve term meaning, occurrence order and duplicates. Finish and close SHALL add no data. Borrow caller streams without flushing or closing them.

#### Scenario: Equivalent output
- **WHEN** the same default-graph sequence is supplied to each output format through both writer APIs
- **THEN** the bytes agree and rereading recovers equal statements up to blank-node renaming
- **AND** the empty sequence writes zero bytes

#### Scenario: Caller failure and early delivery
- **WHEN** a source supplies a complete statement and withholds the next until callback completion
- **THEN** the reader delivers the completed statement without requiring the next statement
- **AND** an input, callback, iterator or output error propagates unchanged, stops processing immediately and leaves borrowed streams open even if earlier bytes are visible
