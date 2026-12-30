# hunspell-interchange Specification

## Purpose

Exchange Hunspell dictionary entries and affix directives as separate ordered sources while retaining the original lexical and rule evidence for later analysis.

## Requirements

### Requirement: Independent line records
The Java API SHALL expose separate immutable dictionary and affix record types. Each reader SHALL deliver one record per physical line synchronously in order, preserving the decoded line without its terminator as `raw`. Preserve duplicates, whitespace and Unicode spelling. Only the selected payload supplies data. Never locate a companion file, resolve flags or aliases, evaluate conditions or generate additional words.

#### Scenario: Explicit role
- **WHEN** a caller reads a selected dictionary member beside a same-named affix file
- **THEN** only dictionary records are delivered and changing the companion leaves their values unchanged
- **AND** reading the affix file separately requires no dictionary

#### Scenario: Streaming and isolation
- **WHEN** a source withholds the next line until the current callback returns
- **THEN** the complete line is delivered without waiting for later data
- **AND** a new payload or concurrent read starts with independent header, line and rule state

### Requirement: Dictionary count
The first line of each `hunspell-dic` payload SHALL be a count record containing one or more ASCII decimal digits representing a nonnegative signed 64-bit value. Treat it as an estimate. Preserve the digits, never preallocate from the estimate and never reconcile it against subsequent entry counts. Every later line is a blank record if empty or composed solely of spaces and tabs, otherwise an entry.

#### Scenario: Approximate header
- **WHEN** a dictionary contains `0001` followed by two homonyms and the word `123`
- **THEN** the header retains `0001` and all three entries survive in order, including the numeric word
- **AND** a header alone is valid and produces no entries

#### Scenario: Missing or invalid header
- **WHEN** a dictionary is empty or begins with a blank, signed, overflowing or nondecimal count
- **THEN** reading fails at record 1 with `SYNTAX` before any callback

### Requirement: Dictionary entry structure
Each entry SHALL expose a nonempty decoded `word`, nullable `flags` and nullable `morphology`. Split off morphology at the first tab or run of ASCII spaces immediately before two ASCII letters and a colon, whichever comes first. Remove the separating run of horizontal whitespace and retain the remaining tail as one string. In the remaining prefix the first unescaped slash after position one introduces a nonempty flag string. Decode `\/` only in the word.

#### Scenario: Literal slashes and phrases
- **WHEN** entries include `а\/б/AB`, `/foo/X`, `/foo`, `#знак` and `бял дом`
- **THEN** the decoded words are `а/б`, `/foo`, `/foo`, `#знак` and `бял дом` with flag strings `AB`, `X`, null, null and null respectively
- **AND** the dictionary reader never treats a leading hash as an affix comment

#### Scenario: Original annotation evidence
- **WHEN** an entry reads `кни́га/01,3 st:книга po:N po:N`
- **THEN** the word keeps its combining accent, flags remain `01,3` and morphology remains `st:книга po:N po:N`
- **AND** a tab followed by a numeric alias preserves that alias as text without lookup

#### Scenario: Incomplete entry
- **WHEN** the word is empty, the flag separator has no flags, flags contain horizontal whitespace, or a morphology separator has no content
- **THEN** the reader fails at that line with `SYNTAX` before delivering it

### Requirement: Affix directives
The `hunspell-aff` reader SHALL distinguish blank lines, full-line comments, ordinary directives, class headers and rules. Ignore initial spaces and tabs for classification. A first nonblank `#` marks a comment. Preserve the first token of each directive as its case-sensitive name and the remaining argument text after separating spaces or tabs. Unknown directives SHALL remain available without interpretation.

#### Scenario: Preserve extensions and aliases
- **WHEN** an affix payload contains blank lines, indented comments, `FLAG long`, `AF 1`, `AF AaBb`, `AM` declarations and an unfamiliar option
- **THEN** each yields its own ordered record and argument text preserves internal spacing, punctuation and inline hashes
- **AND** no aliases, counts or flag modes outside prefix and suffix classes change how subsequent lines are split

#### Scenario: Encoding declarations
- **WHEN** an ordinary `SET` directive is present
- **THEN** its first argument must identify `UTF-8` case insensitively or the reader fails with `SYNTAX` at that line
- **AND** absent `SET` leaves strict UTF-8 decoding in effect

### Requirement: Prefix and suffix class structure
Outside a class, `PFX` or `SFX` SHALL begin a header with a flag, `Y` or `N` cross-product marker and a nonnegative ASCII decimal rule count fitting a signed 64-bit value. Consume exactly that many matching rule directives, excluding blank and comment lines. Each rule SHALL have the same directive and flag, a strip token and an add token, optionally followed by condition and morphology. Preserve tokens literally.

#### Scenario: Continuation flags
- **WHEN** `SFX A Y 1` is followed by a comment and `SFX A 0 и/B [^а] is:pl`
- **THEN** the header reports flag `A`, cross-product `Y` and count `1`, and the comment does not consume the rule
- **AND** the rule exposes strip `0`, add `и/B`, condition `[^а]` and morphology `is:pl` without executing or expanding them

#### Scenario: Class boundaries
- **WHEN** a zero-count class or the last rule of a class is followed by another header
- **THEN** the next header begins a new independent class
- **AND** a bad count, mismatched directive or flag, malformed rule or unexpected directive inside a class fails at the offending record with `SYNTAX`

#### Scenario: Truncated block
- **WHEN** a payload ends with rules outstanding
- **THEN** reading fails with `SYNTAX` at the next expected line and no later member supplies the missing rules

### Requirement: Encoding, limits and ownership
Both formats SHALL use strict UTF-8, a positive per-line byte limit defaulting to 8388608 and memory independent of total line count and declared counts. Count all line bytes except terminators and any stripped marker. Accept LF, CRLF and an unterminated final line. Reject bare CR. Reject an initial BOM unless explicitly configured to remove one per payload. Never normalize, flush or close caller streams.

#### Scenario: Exact boundaries
- **WHEN** a multibyte line fits the budget exactly
- **THEN** it succeeds, one extra byte fails with `LIMIT` before delivery or emission, and the same bound applies to comments and headers
- **AND** a trailing LF creates no extra blank record and an empty affix payload has zero records

#### Scenario: Safe diagnostics
- **WHEN** invalid UTF-8, malformed Java UTF-16, an unexpected BOM or a bare CR is encountered
- **THEN** malformed encoding gives `ENCODING` and invalid input framing gives `SYNTAX`
- **AND** codec errors use `RecordFormatException` with only the format ID, one-based line within that read or output session and reason

#### Scenario: Caller failures
- **WHEN** a stream, iterator or callback throws
- **THEN** the original failure propagates immediately, further requests stop and any earlier output can remain visible

### Requirement: Single-pass Hunspell writers
Both Java writers SHALL support iterable and session output with identical results. Validate each supplied line against its role, record kind and current state before writing its raw UTF-8 content followed by LF. Add no BOM. Reject inconsistent records, embedded line breaks and invalid ordering with `UNREPRESENTABLE`. Finish SHALL check completeness. Close alone SHALL never finish or repair the output.

#### Scenario: Dictionary serialization
- **WHEN** a caller supplies a count record followed by entries and blanks in one pass
- **THEN** the count is written unchanged even if approximate, with no seek, recount or second iterator
- **AND** an entry before the header or a second typed header fails before that line is written

#### Scenario: Incomplete output
- **WHEN** a dictionary session finishes without a header or an affix session finishes inside a class
- **THEN** finish fails with `UNREPRESENTABLE` at the next expected record and appends no bytes
- **AND** a count of `0` alone writes a valid empty dictionary while an empty affix session succeeds with zero bytes

#### Scenario: Stable values
- **WHEN** records from either reader are written in order and read again
- **THEN** all record values are equal, including escaped words, original flags, unknown options, comments, blanks and rule text
- **AND** only line endings, the final terminator and an explicitly stripped BOM can differ from the input bytes
