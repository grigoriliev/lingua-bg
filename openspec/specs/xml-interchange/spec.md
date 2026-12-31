# xml-interchange Specification

## Purpose

Exchange linguistic XML as bounded element records that preserve the sequence of text and markup and can be selected independently of the source namespace prefixes.

## Requirements

### Requirement: Immutable element values

The Java API SHALL expose immutable element values with an expanded name, attributes keyed by expanded name, and ordered content consisting of text and nested elements. A name is a namespace URI and an XML local name. Preserve parsed code points, whitespace, child order and duplicates. Ignore comments, processing instructions, prefix spelling and namespace declarations as data. Merge adjacent text and omit empty text.

#### Scenario: Mixed content
- **WHEN** an element contains `а<![CDATA[б]]><!--note--><b>в</b> г&amp;д`
- **THEN** its content is the text `аб`, the element `b` containing `в`, and the text ` г&д` in order
- **AND** different parser chunk boundaries yield equal values without trimming or Unicode normalization

#### Scenario: Expanded names
- **WHEN** an element in a default namespace has both an unprefixed attribute and a prefixed attribute with the same local name
- **THEN** the first attribute has no namespace and the second retains its bound namespace URI
- **AND** changing only prefixes or attribute order leaves the value equal and repeated children remain separate

#### Scenario: Detached subtree
- **WHEN** a selected child uses a prefix declared on an ancestor with its own `xml:lang`
- **THEN** the selected names retain their resolved namespaces and only attributes physically present on the selected elements are included
- **AND** modifying any original caller collections cannot affect a constructed value

### Requirement: Local XML input

Each read SHALL accept one well-formed namespace-aware XML 1.0 document encoded in strict UTF-8 with an optional single leading UTF-8 BOM. Allow a matching encoding declaration, predefined entities and character references. Reject DTDs and disable external entities, external resource access, schema processing and XInclude expansion. No input-controlled reference SHALL cause a file or network lookup.

#### Scenario: Unsafe or unsupported input
- **WHEN** a payload declares an internal or external DTD, uses an undeclared entity or prefix, repeats an expanded attribute name, specifies XML 1.1 or declares another encoding
- **THEN** the reader fails with `SYNTAX` without resolving references or exposing parser messages
- **AND** malformed UTF-8 fails with `ENCODING`

#### Scenario: Inert references
- **WHEN** elements contain schema location hints, an inclusion element or a stylesheet processing instruction
- **THEN** the reader treats names and attributes as ordinary data, ignores the processing instruction and performs no additional access

### Requirement: Whole document by default

Without a record path, the reader SHALL deliver exactly one root element per selected payload after validating the complete document. A missing root, multiple roots or illegal trailing content SHALL fail before delivery.

#### Scenario: A collection remains one record
- **WHEN** the default reader processes `<lex><entry/><entry/></lex>`
- **THEN** it delivers one `lex` value with both children intact

#### Scenario: Invalid document end
- **WHEN** a payload is empty or contains `<lex/><extra/>`
- **THEN** the reader reports `SYNTAX` at record 1 with no callback

### Requirement: Stream an explicit element path

A nonempty absolute `recordPath` SHALL match the document root followed by exact direct-child steps using expanded names. Deliver a matching subtree synchronously when its end tag closes in encounter order. Parse all remaining content to document end. Unmatched nodes produce no callbacks. Reset path state for each payload.

#### Scenario: Match by namespace and depth
- **WHEN** a path selects `{urn:bg}lex` then `{urn:bg}entry` and the document uses both default and explicit prefixes for that URI
- **THEN** every matching direct child is delivered exactly once regardless of prefix
- **AND** entries in another namespace or under an extra container are excluded while nested content inside a match stays intact

#### Scenario: Early delivery and no matches
- **WHEN** a source withholds the next entry until the callback for a completed match returns
- **THEN** the callback runs before the next entry is required
- **AND** a valid document with no matches succeeds with zero records

#### Scenario: Malformed tail
- **WHEN** two matching elements close before a malformed unselected sibling is encountered
- **THEN** the read fails at prospective input 3 and the two earlier callbacks remain valid observations of partial progress

### Requirement: Bounded processing and diagnostics

Both directions SHALL limit each record to its deterministic standalone XML serialization size in UTF-8, default 8388608 bytes, and 65536 combined elements, attributes and text runs. Enforce positive `maxDepth` (default 64, maximum 128) from the document root at depth 1, including skipped subtrees and any output wrapper. Memory SHALL be independent of total record count.

#### Scenario: Exact record boundary
- **WHEN** the record is `<a>ѝ</a>` with a nine-byte budget
- **THEN** it fits in both directions and an eight-byte budget fails with `LIMIT` before delivery or emission
- **AND** source spelling `<a>&#x45D;</a>` produces the same record size

#### Scenario: Bound skipped input
- **WHEN** a selected or skipped branch exceeds the depth limit, a single markup construct exceeds 1048576 source bytes, or a start tag declares more than 1024 attributes including namespace declarations
- **THEN** parsing stops with `LIMIT` even outside a matched subtree
- **AND** many valid sibling records can exceed the per-record budget in aggregate

#### Scenario: Distinct sibling names
- **WHEN** a document larger than the available heap interleaves selected records with hundreds of thousands of uniquely named skipped siblings
- **THEN** extraction finishes with the expected record count and digest without retaining a document-wide set of names

#### Scenario: Failure isolation
- **WHEN** the codec detects a format error or an exceeded limit
- **THEN** it raises `RecordFormatException` with `xml`, the one-based attempted input in this payload or output in this session and the reason only
- **AND** caller stream and callback failures instead propagate unchanged, stop processing and leave caller streams open and unflushed

### Requirement: Deterministic element serialization

Iterable and session writers SHALL produce equal namespace-correct XML 1.0 in UTF-8 without a BOM, declaration, added whitespace or final newline. Use explicit end tags, deterministic namespace prefixes and attribute order, and escaping that preserves parsed values. Reject invalid names, illegal XML characters and inconsistent namespace bindings before writing the affected record.

#### Scenario: Independent round trip
- **WHEN** a selected subtree uses inherited prefixes, unqualified attributes, mixed content, reserved characters and character references for significant whitespace
- **THEN** serialization supplies all necessary declarations and rereading the standalone result gives an equal value
- **AND** equivalent values serialize identically regardless of their original prefixes or attribute insertion order

#### Scenario: Invalid value
- **WHEN** an invalid element reaches a writer
- **THEN** it fails with `UNREPRESENTABLE` for invalid XML structure or characters, `ENCODING` for malformed UTF-16 or `LIMIT` for an exceeded budget
- **AND** no bytes of the rejected record are emitted

### Requirement: Output document framing

The default writer SHALL require exactly one element and defer publication until successful finish. An explicit Java wrapper name SHALL permit zero or more elements in one document, with each accepted record a direct child in order. Closing alone SHALL never finish a session. Previously written bytes can remain visible on failure.

#### Scenario: Single-root cardinality
- **WHEN** the default writer finishes empty or a second element is offered
- **THEN** it fails with `UNREPRESENTABLE` at output 1 or 2 respectively and writes no document
- **AND** a single accepted element is published once at finish

#### Scenario: One wrapper across visits
- **WHEN** a session with wrapper `records` accepts one empty `e` element from each of two payloads
- **THEN** successful finish produces `<records><e></e><e></e></records>` and an empty successful session produces `<records></records>`
- **AND** each accepted element is written before the next is requested and abandonment adds no closing tag
