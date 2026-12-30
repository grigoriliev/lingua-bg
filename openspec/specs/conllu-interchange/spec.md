# conllu-interchange Specification

## Purpose

Exchange annotated sentences through the streaming pipeline while preserving the original row order, sentence comments and lexical annotations needed for later processing.

## Requirements

### Requirement: Immutable sentence records
The Java API SHALL represent one sentence as immutable ordered lists of leading comment strings and annotation rows. Each row SHALL expose the ten strings ID, FORM, LEMMA, UPOS, XPOS, FEATS, HEAD, DEPREL, DEPS and MISC in that order. Callers SHALL be able to distinguish words, multiword tokens and empty nodes without numeric conversion of the ID. Preserve code points, duplicates and literal underscores.

#### Scenario: Preserve metadata and annotations
- **WHEN** a caller reads a sentence containing repeated comments, a tab in a comment, distinct spellings `ѝ` and `ѝ`, and annotations containing pipes, colons or equals signs
- **THEN** comments retain the leading hash and all content except line endings, and each column retains its exact string without normalization, splitting or sorting
- **AND** constructing a sentence from mutable lists and changing those lists later leaves the sentence unchanged

#### Scenario: Placeholder fidelity
- **WHEN** a row contains `_` in FORM or LEMMA and unspecified annotations
- **THEN** the reader and writer preserve each underscore without assigning nulls or inferring missing values

### Requirement: Sentence boundaries and encoding
The reader SHALL decode strict UTF-8, accept LF and CRLF, and reject bare CR. It SHALL deliver each sentence synchronously at an empty line or at payload end after the last row, including an unterminated last row. Ignore empty lines outside sentences. Reject an initial BOM unless explicitly configured to strip one per payload. A comment begins with `#` in the first position and is allowed only before rows.

#### Scenario: Early delivery
- **WHEN** the input withholds the next sentence until the first empty separator line triggers delivery
- **THEN** the reader delivers the complete first sentence before requesting more input and delivers an identical second sentence separately at EOF

#### Scenario: No synthetic records
- **WHEN** a payload is empty or contains only empty lines
- **THEN** zero records are delivered
- **AND** leading, repeated and trailing empty lines never produce additional records

#### Scenario: Invalid framing
- **WHEN** a comment follows a row without an empty separator, a comment block ends without rows, a line contains only spaces, or a bare CR occurs
- **THEN** the current sentence fails with `SYNTAX` before delivery and pending comments never transfer to a later payload

#### Scenario: Encoding and marker handling
- **WHEN** malformed UTF-8 occurs in a comment or field
- **THEN** the reader fails with `ENCODING` without replacing bytes
- **AND** a leading UTF-8 BOM fails with `SYNTAX` by default, stripping permits one initial marker and a second initial marker fails

### Requirement: Ten-column structural validation
Readers and writers SHALL require exactly ten nonempty fields separated by single tabs, with no quoting or escaping. Only FORM, LEMMA and MISC can contain ASCII spaces. Reject CoNLL-U Plus `# global.columns =` declarations. Word HEAD SHALL be `_`, `0` or a positive canonical integer naming a word in the same sentence. Other word annotations remain opaque strings.

#### Scenario: Incomplete annotation
- **WHEN** an integer word row has unspecified HEAD and DEPREL, spaces in FORM and a language-specific XPOS
- **THEN** the sentence is accepted without requiring treebank metadata, a tag inventory or a dependency tree

#### Scenario: Malformed layout
- **WHEN** a row has nine or eleven columns, an empty cell, a space in UPOS, a decimal word HEAD or a reference to an absent word
- **THEN** the reader rejects the entire sentence with `SYNTAX`
- **AND** a declared Plus layout fails even when it also uses ten columns

### Requirement: Sentence-local identifiers
Each sentence SHALL have at least one word. Word IDs SHALL run consecutively from 1. Accept nonoverlapping ranges `i-j` immediately before word i with i less than j and both words present. Accept empty nodes `i.k` directly after word i or at sentence start for i equal to 0, with consecutive suffixes from 1 at each anchor. All components SHALL use ASCII decimal digits without leading zeros.

#### Scenario: Relative order
- **WHEN** structurally valid rows have IDs `0.1, 1-2, 1, 1.1, 2, 3`
- **THEN** all six rows survive in that order and only `1`, `2` and `3` count as words
- **AND** a series of empty nodes through `1.10` places it after `1.9` and retains its exact spelling

#### Scenario: Invalid sequence
- **WHEN** a sentence contains a duplicate or skipped word, `01`, `1.0`, a skipped suffix, an unanchored node, a reversed, incomplete or overlapping range, or a row between a range and its first word
- **THEN** the sentence fails without reordering or renumbering

#### Scenario: Row-specific constraints
- **WHEN** a multiword token contains any specified field beyond ID, FORM and MISC except FEATS equal to `Typo=Yes`
- **THEN** the sentence fails
- **AND** an empty node fails if HEAD or DEPREL differs from `_` or DEPS equals `_`

### Requirement: Bounded processing and diagnostics
Both directions SHALL limit each sentence to 65536 nonempty lines including comments and a positive configurable byte budget (default 8388608). Count encoded content with tabs and actual line endings between nonempty lines. Exclude a stripped BOM, the last row terminator and empty separator lines. Codec errors SHALL use `RecordFormatException` with `conllu`, one-based sentence number and reason only. Memory SHALL be independent of total sentence count.

#### Scenario: Exact budget
- **WHEN** a sentence fits its byte and line limits exactly
- **THEN** it succeeds and the budgets reset for the next sentence
- **AND** one extra encoded byte or nonempty line fails with `LIMIT` before delivery or emission, including for a long unterminated line

#### Scenario: Local input and session output
- **WHEN** a reader encounters a malformed second sentence in a new archive member after three successful sentences in the preceding member
- **THEN** the input error identifies sentence 2 of that read, without any annotation or member name
- **AND** a writer accepting the four valid sentences across visits numbers its next attempted sentence 5

### Requirement: Deterministic sentence output
Iterable and session writers SHALL validate each sentence under the same structural rules before emitting its bytes. Write UTF-8 without a BOM, LF after each comment and row, and one additional LF after each sentence. Never flush or close borrowed streams. Readers and writers SHALL stop on the first failure and propagate underlying I/O and callback exceptions unchanged.

#### Scenario: Equivalent output
- **WHEN** both writers consume the same sentences, including duplicates, from CRLF input with no final separator
- **THEN** the resulting bytes are identical and rereading yields equal sentence values
- **AND** each successful acceptance includes its final blank line, finish and close append nothing, and an empty sequence writes zero bytes

#### Scenario: Invalid output
- **WHEN** a caller supplies a structurally invalid sentence, a field containing a tab or line break, or a comment containing a line break
- **THEN** the writer fails with `UNREPRESENTABLE` before writing that sentence
- **AND** malformed UTF-16 instead fails with `ENCODING` and earlier successful output remains intact

#### Scenario: Interrupted operation
- **WHEN** a callback, input or output stream fails during processing
- **THEN** no further sentences are requested or delivered, caller streams remain open and partial bytes from a failing output stream may remain visible
