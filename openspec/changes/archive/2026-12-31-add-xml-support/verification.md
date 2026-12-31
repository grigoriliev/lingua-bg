# Verification

## Baseline at 3ba40ef

Maven 3.9.9 on Debian OpenJDK 21.0.13.1 ran 216 Interchange tests with
zero failures, errors or skips using `mvn -f lingua-bg-interchange/pom.xml test`.
The classpath launcher returned these LF-terminated lines.

```text
conllu read,write
csv read,write
hunspell-aff read,write
hunspell-dic read,write
json read,write
jsonl read,write
text read,write
tsv read,write
```

The public extraction signatures from javap, with package names omitted, include

```text
static <I,O> ExtractionSummary Extraction.run(ExtractionRequest<I,O>, RecordTransform<I,O>, OutputStream, OutputStream) throws IOException
ExtractionRequest(ResourceSource, ResourceFormat<I>, ResourceFormat<O>, ExtractionDeclaration)
ExtractionRequest(ResourceSource, ContainerOptions, Codec<I>, Codec<O>, ExtractionDeclaration, Mode)
Codec(ResourceFormat<T>)
Codec(ResourceFormat<T>, TextFormatOptions, JsonFormatOptions)
```

Representative default copy configuration SHA-256 values from the passing
`unchangedDefaultCopyConfigurations` test are

| Format | SHA-256 |
| --- | --- |
| text | `1505eba7fff6a6422adac37f5a1ad048f91e5f0736c3e418352bc6e3a8badb7c` |
| csv | `646607d728f0a6b0433c0549c1da5123d3c990a1ffa76c145624b28b2fa9f32c` |
| jsonl | `95f9511672434d78c9e8760be984d25faedc71600505cad01ea58127c3f65107` |

## SAX retention probe

On the same JDK with `-Xmx32m`, use one
`SAXParserFactory.newDefaultNSInstance()` parser per document. Enable secure
processing, disallow DOCTYPE, disable external general and parameter entities,
external DTD loading, XInclude and validation, deny external DTD and schema
access, and set depth, attribute and name limits to 64, 1024 and 1048576.
Feed an InputSource backed by a Reader generating one tag at a time, with
a DefaultHandler retaining no events. Wrap 500000 empty children in one root.

- Cycling through 100 names (`name100000` through `name100099`) completed.
- Using `name1` through `name500000` exhausted the heap between the 200000
  and 250000 progress markers. Depth was only two.
- The JDK Xerces SymbolTable bytecode shows growing buckets with strong
  references to entries containing strings and character arrays.

This contradicts the design's bounded symbol table assumption even when
the application skips every child. A per-record budget cannot bound that state.

## Implementation evidence

The reader uses Woodstox 7.1.1 with Stax2 API 4.2.2. Woodstox normally
builds a strong per-document symbol table. The private factory supplies
a table that canonicalizes through String.intern without keeping its own
entries. The JVM can reclaim names once the parser and caller release them.
Keep the version pinned and rerun the constrained-heap check on upgrades.

The [module README](../../../lingua-bg-interchange/README.md#xml) specifies
the format and profile rules. The [developer guide](../../../lingua-bg-interchange/DEVELOPER_GUIDE.md#round-trip-an-xml-entry)
shows the detached round trip. Scenario evidence is grouped below.

| Scenarios | Checks |
| --- | --- |
| Mixed content, expanded names, detached subtrees | XmlValueTest and XmlReaderTest check copying, equality, namespace resolution, duplicate children, text coalescing and inherited context loss. |
| Unsafe or unsupported input, inert references | XmlReaderTest checks version, encoding, BOM, duplicate attributes, undeclared names, forbidden declarations, disabled features and a resolver that fails on any access. The sandbox denied a loopback listener, so the final test instruments resolution directly. |
| Collection root, invalid document end, exact depth, early delivery, no matches and malformed tails | XmlReaderTest checks both modes with withheld input, prospective record numbers, concurrent reads and one-byte chunks. XmlExtractionTest verifies fresh state across members. |
| Exact boundary, skipped constructs, failure isolation and distinct names | XmlReaderTest and XmlWriterTest cover nine-byte records, depth, oversized markup, attribute counts, borrowed streams and exception identity. XmlHeapCheck ran two concurrent extractions with 32 MiB total, each verifying 50000 records and SHA-256 across 500000 distinct skipped names. A separate 32 MiB probe streamed 64 MiB of skipped text, round-tripped supplementary names and text, accepted 65536 items and rejected 65537. |
| Independent round trip, invalid values, single root and wrapped visits | XmlWriterTest checks deterministic bytes with an independent JDK DOM parser, abandoned sessions, wrapper timing, cardinality and invalid values. XmlExtractionTest checks a single wrapper across visits and its byte identity. |
| Java lookup, family and custom isolation, iterable-only and session lookup | BuiltInFormatsTest, ResourceRegistryTest and a standalone named client resolved the expected handlers and rejected wrong classes. |
| Help, empty and custom listings, packaged formats, invalid invocations and discovery compatibility | CommandRunnerTest and CommandProcessTest check exact output. Both packaged launch paths matched for help, all nine lines, XZ inspection and listing, ZIP listing and both XML extractions. |
| Nested selection, existing options, sentence, Hunspell and XML settings, exact expanded names and disallowed queries | ResourceProfileTest, existing format profile suites, XmlProfileTest and ProfileCommandTest cover the closed grammar and validation before opening a source. |
| Whole nodes, qualified attributes, repeated and missing text, ambiguous selectors, multiple members, no matches and late failure | XmlProfileTest and ProfileCommandTest compare exact data, totals, field order, empty results and CLI status and publication in both trace modes. |
| Equivalent selections, private configuration, projection and compatibility | XmlProfileTest, XmlExtractionTest and existing extraction suites check prefix equivalence, source differences, compact JSON digests, selector changes, defaults, redaction and non-XML behavior. |
| Per-member positions, trailing errors, mapping, output failures and wrapped zero-output identity | ReportCheck reconciles ranges and terminal totals. XmlExtractionTest and XmlProfileTest check READ, TRANSFORM, WRITE and FINISH including JSON depth, byte and overlapping selection limits. |

## Compatibility

A separate named JDK 21 client required only Interchange. It resolved all nine
keys, used the original Codec constructors and record pattern, and confirmed
it could not read java.xml, Woodstox or Stax2 through Interchange.
The javap comparison showed only the additional Extraction.run overload.
The packaged examples for registration, TSV, Transfer, Combine and the JSON
and XML developer guide examples matched the documented output.

Core passed its 33 tests and the packaged dictionary, lemma ordering and
bundle checks on Java 11 and 21 on both paths. Duplicate diagnostics were
expected. After reinstalling Core, standalone Audit verified with no tests.
Both launch paths reported the empty key once, bg twice and en once. Empty
Turtle produced just the heading and blank line. The freedict check returned
3. Class file major versions were 55 for Core and 65 for Audit, Interchange
and the XML reader test.

## Final JDK 21 results

- `mvn -f lingua-bg-interchange/pom.xml clean verify` and
  `mvn -pl lingua-bg-interchange -am clean verify` each ran 236 tests.
- `mvn clean verify` succeeded across the reactor with 33 Core tests,
  an empty Audit test phase and 236 Interchange tests. No failures, errors
  or skips. The full JDK 21 under /tmp/rp-jdk supplied the release metadata
  missing from the system runtime.
- The final packaged CLI and Java examples matched on fresh destinations.
  The XML archive profile configuration hash was
  `921b69ac90e8d9cbc679e3b05012e9cb69c9f3647127028a2a8eb2875f8ee19c`.
  The plain document example produced
  `18c51ed047b36b7802b5204c5533d20a1e1c1493942faf45ca8b0ac2bcc66c55`.
- `openspec validate add-xml-support --strict` passed.
  `openspec validate --all --strict` passed all 16 items.
