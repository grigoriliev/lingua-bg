# Lingua-BG architecture and decision history

Baseline [c3c7330](https://github.com/grigoriliev/lingua-bg/commit/c3c7330). VERIFIED means direct source, configuration or observed behavior. DOCUMENTED means an existing description or comment. HISTORICAL identifies Git evidence. INFERRED denotes interpretation. UNKNOWN flags decisions that need maintainer input. Labels apply to the following block.

## Maven reactor

The [root POM](pom.xml) aggregates Core, Audit and Interchange. No module inherits from it. Audit’s Maven dependencies on Core and Interchange determine build order when the coordinates match. Keep both versions aligned to avoid resolving a different snapshot. Simplicity stays outside the reactor. The root sets `maven.deploy.skip=true` locally, so the three JAR projects retain their own deployment settings.

## Boundaries

DOCUMENTED — The original README and POM descriptions identify a Bulgarian linguistic data library and a command-line auditor. INFERRED — Likely consumers are Java developers working with lexical data and curators inspecting RDF datasets.

VERIFIED — Read the [Core descriptor](lingua-bg-core/src/main/java/module-info.java), [Audit descriptor](lingua-bg-audit/src/main/java/module-info.java) and [Interchange descriptor](lingua-bg-interchange/src/main/java/module-info.java) alongside the POMs. Each named module exports just its namesake package. The distinction matters for clients on the module path. Classpath access can expose additional public types.

| Component | Maven compile dependencies | Java module boundary |
| --- | --- | --- |
| eu.ideya.lingua.bg.core | eu.ideya:simplicity:0.1.0-SNAPSHOT | Requires Simplicity. Exports dictionary, grammar, tag, stress and I18n APIs. Does not export core.util. |
| eu.ideya.lingua.bg.audit | Core and Interchange 0.1.0-SNAPSHOT, Commons CLI 1.11.0, Gson 2.15.0, apache-jena 6.4.0 (POM) | Requires Core and Interchange privately, CLI, Gson, Jena ARQ/Core, Commons Compress/Lang3 and Simplicity. Neither audit.rdf nor audit.internal is exported. |
| eu.ideya.lingua.bg.interchange | Commons CLI 1.11.0, Commons Compress 1.28.0, XZ 1.12, Gson 2.15.0, Woodstox 7.1.1, RDF4J model and Rio 6.1.0, SLF4J 2.0.20 | Uses private requirements including java.xml and filename-derived RDF4J modules. Exports record contracts, local resource access, the registry and the CLI entry point. |

VERIFIED — Audit uses Simplicity's StreamUtils through the Maven dependency graph. Core supplies the transitive Maven dependency and BulgarianStress for occurrence counting. Changing either POM can therefore break the other build. No DI container, reflective registration, service-provider declarations, explicit annotation processors, native bindings, database or server in project sources. Application diagnostics use console streams and stack traces. Third-party libraries can log separately.

## Following a word through Core

VERIFIED — Source paths below are relative to [core](lingua-bg-core/src/main/java/eu/ideya/lingua/bg/core).

1. `BgGrammarType.getTypeId(String)` accepts integer codes 1–208 with optional lowercase a/b/c suffix and returns -1 on invalid input. The masks place the code at bits 23–30 and suffix at 21–22. The comment mentions bit 31, but the code mask is eight bits. `GrammaticalLabel` combines type and class-dependent features in one integer UID. Use the returned value of an encoder. The same number travels through indexes, tag conversion and files.
2. `BTBUtils` converts BTB-TS tags and can supply a synthetic type when none is specified. Rendering and parsing are asymmetric. For example, getTag dispatches I/T/R while the typed getGrammLabelUid switch lacks those branches. differentTags ignores '-' on either side and extra trailing positions. hasFeatures instead requires every specified feature position in the candidate. `I18n` initializes Simplicity bundles for labels, errors and messages under src/main/resources/eu/ideya/lingua/bg/core/langprops. Its locale list contains en_US.
3. `WordEntry` assigns a class-wide incrementing ID on construction. A lemma has lemmaId -1. A form references the lemma ID. Beware argument order — the constructor takes spelling, lemma ID, UID while addWord takes spelling, UID, lemma ID. equals and ordering use ID. sameAs uses spelling and UID. Duplicate checking uses all three of spelling, lemma ID and UID.
4. `BgDictionary.addWord` maintains indexes by exact spelling, grammatical UID and entry ID. size counts spellings and getTokenCount counts stored IDs. findLemmas resolves links and removes repeated lemma IDs. getLemmas examines only headwords. For lexeme traversal, **construct and add each lemma followed by all its forms before the next lemma**. getLexeme scans higher IDs to the next lemma without checking the form links. Out-of-order entries can produce different answers between traversal and lookup. `Lexeme.sameAs` ignores form order and assumes no duplicates. The exposed forms array is mutable.
5. The dictionary also supports substring/suffix and grammatical searches, ambiguity statistics, iteration and lexeme comparison. `util/StressUtils` separately detects combining acute/grave marks after NFD normalization and finds the first stressed grapheme's start using BreakIterator. It handles standalone ѝ explicitly.
6. [BulgarianStress](lingua-bg-core/README.md#bulgarian-stress) analyzes one spelling independently of dictionary state and entry IDs. It groups marks in NFD and recomposes each group without accents to identify vowels, preserving й. The immutable result separates one-based vowel positions from zero-based NFD code point indices for malformed marks. The NFC comparison key retains standalone ѝ and malformed accents. Dictionary keys remain exact.

### File boundaries

VERIFIED — Consult BgDictionary and BTBUtils before interchanging data.

| Path | Representation and ownership |
| --- | --- |
| exportToFile / importFromStream | UTF-8. Each lemma starts with a blank line, then alternating spelling and decimal UID lines for lemma and forms. Import appends, creates new IDs, disables duplicate checking and closes its reader and supplied stream. Truncation can leave partial results. |
| exportLemmasToFile / importLemmasFromFile | Separate lemma-only text routines. Do not feed this directly to the full dictionary reader. |
| BTBUtils.loadGrammarTypeResource | UTF-8 type header, tab-separated word and tag rows, blank-separated lexemes. A type can carry forward. Checks lexical class, replaces synthetic type and closes the reader. Catches and prints parsing exceptions. |
| writeToFile / readFromFile | Java object streams write and replace spelling, UID and ID maps in that order. Use only trusted inputs. Deserializing each WordEntry advances the shared counter to at least its ID. Even a partial read can leave gaps. Allocation remains sequential and assumes the next ID fits in an int. |

## Exchanging records

VERIFIED — [Interchange](lingua-bg-interchange/README.md) runs on Java 25 independently of Core and Audit. Applications register readers and writers by exact format identifier and record class. Each registry snapshot lists the available directions in identifier order. `BuiltInFormats.registry()` supplies the packaged CLI and Java callers with all twelve formats in both directions. `TextFormats.registry()` retains CSV, text and TSV. `JsonFormats.registry()` provides JSON and JSON Lines. `ConlluFormats.registry()` exchanges one immutable sentence per record, including comments and every row kind. `HunspellFormats.registry()` exchanges dictionary and affix files independently, one physical line per record. Per-payload parsers check dictionary headers and outstanding rule counts. Profile mappings filter layout and dictionary counts while retaining their input positions. Custom builders start empty.

[RDF handlers](lingua-bg-interchange/README.md#rdf-statements) exchange immutable `RdfStatement` values. Resource terms are absolute IRIs or scoped blank nodes. Literals carry a lexical string, datatype and optional language. A null graph means the default graph. One Rio parser and value factory per read deliver statements directly, preserving occurrences. Token, nesting, base and prefix limits bound parser state. The writer numbers scopes in encounter order and buffers one expanded line. No RDF4J types appear in the exported API. `ExtractionOptions` holds independent XML and RDF settings for each direction. Audit still uses its separate Jena model.

[XML handlers](lingua-bg-interchange/README.md#xml) use a private Woodstox reader per payload with a lexical byte guard and canonical names without a document-wide cache. Only a selected subtree and open ancestry need to remain live. Document mode waits for full validation. The encoder also measures input records and assigns deterministic local prefixes. XML settings use private selection hashes in reports.

JSON handlers frame bounded UTF-8 records and use Gson internally for strict token parsing and generation. Immutable `JsonValue` trees preserve number spelling, object order and explicit nulls. A document is one record by default. JSON Lines and explicit array-element mode process one record at a time. Document output waits for finish, while array output defers only the closing bracket after the first element. See the [JSON rules](lingua-bg-interchange/README.md#json-and-json-lines).

Text records are strings. CSV and TSV share immutable positional `DelimitedRow` values. Each reader scans bytes, counts original syntax and decodes completed fields as strict UTF-8. Writers buffer one encoded record, including CSV escape expansion, before writing it and LF. `TextFormatOptions` controls initial marker removal on input and per-record limits in both directions. Input numbering restarts per payload. Output numbering spans a writer session and counts each emitted record. The visitor can pair a `RecordFormatException` with its `ResourceLocation`.

`ResourceSource` opens a local file per operation. `inspect` follows compression through the first archive or payload. `list` uses the same depth-first traversal as Java visitors. The traversal owns its streams and lends a scoped view to each visitor. Limits and embedded ZIP capacity belong to one operation. TAR is sequential. Root ZIPs use the file channel, and embedded ZIPs use bounded memory for seekable metadata checks. Containers add no record registrations.

An optional `StreamingResourceWriter` shares the ordinary writer slot and descriptor. `ResourceRegistry.streamingWriter` checks the exact typed key and session support. `RecordPipeline.run` opens one session, forwards each emission synchronously through any composed transforms and finishes only after the producer returns. A producer can cover an entire archive visit. Closing always releases resources and never writes a success trailer. The iterable bridge drives the same session lifecycle. Pipeline storage is independent of total record count. Codec buffers and any data retained by application callbacks are separate.

[Extraction.run](lingua-bg-interchange/README.md#extraction-provenance) optionally fingerprints a stable regular file in a separate sequential pass before traversal. One producer spans all selected payloads. A second JSON Lines session records settings, totals and byte identities. Explicit RECORDS mode adds anonymous layer positions and contiguous acceptance ranges per input. The data digest becomes final only after pipeline cleanup. Callers must check both destinations after closing them. Existing direct calls incur no extra pass.

[Resource profiles](lingua-bg-interchange/README.md#resource-profiles) are immutable, validated projections shared safely across runs. The loader borrows its input. ResourceProfiles dispatches a typed built-in reader through the same extraction pipeline to the default JSON Lines writer. Each visit gets fresh header resolution and a normal end check before its payload position clears. Public transforms keep their original lifetime. Both destinations remain caller-owned.

Profile id and version declare the transform. Its SHA-256 covers compact UTF-8 JSON with schemaVersion, effective header and ordered fields (target then selector), without LF. Version 1 configuration separately includes traversal and codec settings. Resource id, release, source and rights references and caller software revision remain outside both digests. The CLI owns its files, retains the separate report and publishes closed data by exclusive hard link.

Handlers borrow caller streams for one synchronous operation. Readers deliver records to a callback and writers consume one pass over the source. Both preserve order and duplicates and stop at the first failure. The caller owns final flushing and closing. The API performs no normalization, UID encoding, ID allocation or lemma grouping.

## Following an audit

VERIFIED — The leading [stress command](lingua-bg-audit/README.md#stress-coverage)
calls StressCoverage separately from the registry. Reviewed runs share metadata
and whole-file checks with source verification and request form processing and
transformation in memory. Direct and reviewed runs feed typed Interchange
records to one accumulator using Core analysis. Only totals survive a run.

Reviewed TSV and XML use ResourceProfiles.run with two bounded in-memory
JSON Lines sinks. Audit verifies the source against ArtifactPass, reconciles
output bytes and records with the extraction summary and counts each selected
string separately. Each TSV header counts once. Only authorized JSON Lines
comparisons pair one pending object with a record event. Links use the
payload-local input and, for XML, the original one-based array index.
Comparison reports bind the effective extraction configuration digest.
Source verification continues to inventory payloads without decoding them.

[LexicalInventoryComparison](lingua-bg-audit/README.md#run-an-inventory-comparison)
preflights all reviewed roles before measuring any artifact. InventoryReader
uses WordInput for single selections and SUMMARY projection for multiple
targets. Candidate shares stress classification with counts and directional
comparison. InventoryRun keeps bounded per-role sets, ordered unions and
diagnostic groups in memory. Only explicit examples retain original support
IDs. The Java and CLI paths measure the same versioned UTF-8 encoding.
No dictionary entries, record links or persistent bundles are created.

[LexicalFeatureCoverage](lingua-bg-audit/README.md#lexical-feature-coverage)
uses the same pin checks and whole-file passes, with a separate mapping policy
for reviewed TSV and XML. ProjectionEvidence reconciles SUMMARY events and
output bytes for each input. FeatureCounts consumes one projected object at
a time and retains bounded exact spellings only for that input. StressCounts
classifies each form. The caller owns the collection load stream. Audit closes
its files and private sinks before releasing immutable aggregates. A checked
failure can carry the failing extraction's progress. It exposes no lexical
results or underlying exceptions.

The [compare command](lingua-bg-audit/README.md#compare-stressed-forms)
uses the same synchronous classifier. Counting retains only counters.
Comparison keeps bounded sorted groups and complete position vectors for both
sides in memory. Only JSON Lines retains occurrence links and malformed reviews.
TSV retains distinct marked origin candidates. Both reviews and all file
measurements precede decoding. A separate Audit receipt binds closed findings
and report bytes. No dictionary entries or IDs are created.

VERIFIED — The leading `source` branch [inspects declarations](lingua-bg-audit/README.md#local-inspection)
before Commons CLI dispatch. Audit closes the local manifest file. SourceManifest
borrows streams and uses private Gson tokens. ScopeValidator binds grants to
one request, layer and review. LemmaInventory preflights before iteration,
collects only matching lemmas in a bounded set and releases results only after
success. The separate source verify command uses Interchange for bounded traversal without record reports. The legacy
Turtle path below runs outside this policy.

VERIFIED — [LinguaBGAudit](lingua-bg-audit/src/main/java/eu/ideya/lingua/bg/audit/LinguaBGAudit.java) parses options with Commons CLI. Help advertises directories, URLs and freedict. The loader actually opens a local FileInputStream for ttl or ttl/ prefixes. It lazily creates one in-memory Jena model shared across selected RDF runs. The CLI has no explicit model or input stream close in this path. Parse and missing-file exceptions are wrapped in RuntimeException. Missing input prints a diagnostic and help and exits 0.

VERIFIED — In the same package, Audit<T> supplies an AuditId, category, description and run(T). AuditRegistry filters by category or first exact ID name. AuditResult exposes its supplied metrics map directly. Extension currently requires explicit registration in internal/DefaultAuditRegistry, which returns an unmodifiable list. The runner dispatches only rdf/RdfAudit implementations. The sole registration, rdf/RdfLabelAudit (METRIC), groups rdfs:label statements by literal language using sorted keys. A nonliteral object fails literal conversion. Its description mentions totals, but no aggregate is emitted.

INFERRED — Separate exports and the generic audit interface suggest reusable contracts with controlled implementation access. Manual registration and RDF-specific dispatch limit external extensibility. No plugin discovery guarantee follows from the interface.

## Decisions visible in Git

HISTORICAL — All eight reachable commits through c3c7330, main and origin/main, no tags or other development branches in this checkout. Seven commits under grigoriliev and one under Grigor Iliev. Short subjects mix project prefixes and refactor/chore labels. No issue-linked decision record found. Recheck with `git log --reverse --stat`, `git show -M a3e29e3` and `git log --follow -- <path>`.

- **One library to two projects.** 140346f and 5935e07 (2024-12-21) established the license, README and root lingua-bg JAR, exporting eu.ideya.lingua.bg. Dictionary, packed labels, BTB conversion and serialization arrived together. 5355bb5 moved properties to Maven resources that day. Earlier design discussions are unavailable.
- **Package identity changed.** a3e29e3 (2026-01-19) moved the root POM and classes into lingua-bg-core, changed artifact, module, package and bundle paths and retained the main method signatures. It also switched lemma export to try-with-resources. 3afc13b updated Core descriptions and Javadoc branding. No old-package facade or migration reader appeared. INFERRED — Old imports, binaries and serialized class names are compatibility risks. Extracting Core fits the later second consumer project, but the commit gives no reason for the split.
- **Two additions with different visibility.** ec4603d (2026-01-21) introduced StressUtils without an export. 85a5536 (2026-01-22) introduced Audit, its registry and Turtle path together. c3c7330 (2026-12-25) only added the IDE ignore rule. No subsequent implementation of other advertised formats, reverts, deprecation cycle or version transition visible.
- **Change frequency.** Core's seven original classes each appear at introduction and extraction when following renames. The POM also received metadata edits. Audit has one introduction. No repeated fix or dependency churn is established. BgDictionary, GrammaticalLabel and BTBUtils merit attention for coupling through stored UIDs and indexes, an INFERRED risk independent of edit counts.

## Limits and open decisions

- **High impact, VERIFIED.** Core’s automated tests cover dictionary ordering, grammatical labels and persistence. Manual smoke checks exercise packaged JPMS consumers. Audit tests exercise exported Java contracts and local Turtle commands on the classpath and module path. IDs and mutable indexes are unsynchronized. No thread-safety guarantee found. SearchQuery.compile discards returned encoded values while accumulating masks. `git blame -L 66,73` on BgDictionary traces the calls to 5935e07 and the FIXME to a3e29e3. The extraction documented an existing problem.
- **Medium impact, VERIFIED.** Missing keys in getWords and findLemma can dereference null despite findLemma's documented null result. checkIntegrity is incomplete. See BTBUtils TODOs on possessors and GrammaticalLabel TODOs for 97a and 137a. Some I/O errors only print stack traces. CLI help and output differ as described above.
- **UNKNOWN.** Which snapshots and downstream clients require binary or serialized compatibility? Which JDKs are supported in practice? Are classpath users relying on unexported packages? Should advertised inputs or totals become real features? Which repository and signing process are approved for publication? No SemVer, support window or deprecation policy established by the snapshot version alone.
