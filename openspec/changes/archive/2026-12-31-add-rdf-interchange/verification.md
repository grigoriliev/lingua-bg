# Verification

## Baseline at 8d23201

OpenJDK 21.0.13.1 and Maven 3.9.9 ran 236 tests with zero failures, errors
or skips using `mvn -f lingua-bg-interchange/pom.xml test`. The classpath
launcher printed the following LF-terminated lines.

```text
conllu read,write
csv read,write
hunspell-aff read,write
hunspell-dic read,write
json read,write
jsonl read,write
text read,write
tsv read,write
xml read,write
```

The passing ConlluExtractionTest default copy configurations include
CSV `646607d728f0a6b0433c0549c1da5123d3c990a1ffa76c145624b28b2fa9f32c`
and JSON Lines `95f9511672434d78c9e8760be984d25faedc71600505cad01ea58127c3f65107`.

Public signatures from javap with package qualifiers omitted

```text
Compiled from "BuiltInFormats.java"
public final class BuiltInFormats {
  public static ResourceRegistry registry();
  public static ResourceRegistry registry(TextFormatOptions, JsonFormatOptions);
  public static ResourceRegistry registry(TextFormatOptions, JsonFormatOptions, XmlFormatOptions);
}
Compiled from "Extraction.java"
public final class Extraction {
  public static <I, O> ExtractionSummary run(ExtractionRequest<I, O>, RecordTransform<I, O>, java.io.OutputStream, java.io.OutputStream) throws java.io.IOException;
  public static <I, O> ExtractionSummary run(ExtractionRequest<I, O>, RecordTransform<I, O>, java.io.OutputStream, java.io.OutputStream, XmlFormatOptions, XmlFormatOptions) throws java.io.IOException;
}
Compiled from "ExtractionRequest.java"
public final class ExtractionRequest<I, O> extends java.lang.Record {
  public ExtractionRequest(ResourceSource, ResourceFormat<I>, ResourceFormat<O>, ExtractionDeclaration);
  public ExtractionRequest(ResourceSource, ContainerOptions, ExtractionRequest$Codec<I>, ExtractionRequest$Codec<O>, ExtractionDeclaration, ExtractionRequest$Mode);
  public final java.lang.String toString();
  public final int hashCode();
  public final boolean equals(java.lang.Object);
  public ResourceSource source();
  public ContainerOptions container();
  public ExtractionRequest$Codec<I> reader();
  public ExtractionRequest$Codec<O> writer();
  public ExtractionDeclaration declared();
  public ExtractionRequest$Mode mode();
}
Compiled from "ExtractionRequest.java"
public final class ExtractionRequest$Codec<T> extends java.lang.Record {
  public ExtractionRequest$Codec(ResourceFormat<T>);
  public ExtractionRequest$Codec(ResourceFormat<T>, TextFormatOptions, JsonFormatOptions);
  public final java.lang.String toString();
  public final int hashCode();
  public final boolean equals(java.lang.Object);
  public ResourceFormat<T> format();
  public TextFormatOptions text();
  public JsonFormatOptions json();
}
```

## Earlier Jena investigation

Using the local Jena 6.4.0 runtime in a separate JVM, initialize Jena,
then for each of Turtle, N-Triples and N-Quads supply 1000 distinct
previously unknown datatype IRIs on string literals via a byte stream
to RDFParser with explicit language and a no-op StreamRDFBase.
After each parse, TypeMapper.getInstance().getTypeByName still returned
all 1000 datatypes for that syntax.

ParserProfileStd.create invokes NodeFactory.getType before calling
createTypedLiteral. TypeMapper.getSafeTypeByName inserts absent values
into a process-wide concurrent map. A per-document node factory alone
cannot prevent that retention. This finding motivated the choice of RDF4J Rio for Interchange.
Audit retains Jena for its model-based metrics.

## Implementation on JDK 25

The checks used Maven 3.9.9 offline, JBR 25.0.5.1 for compilation and
execution, and the compatible Simplicity snapshot. The JBR distribution
lacks the `jar` and `javap` commands. The JDK 27 tools created the synthetic
ZIP and listed signatures. All Interchange examples ran with Java 25.

### Contracts and packaging

- `mvn -f lingua-bg-interchange/pom.xml clean verify` and
  `mvn -pl lingua-bg-interchange -am clean verify` each ran 254 tests with
  zero failures, errors or skips. Interchange resolves independently of
  Simplicity, Core and Audit.
- `mvn clean verify` ran 33 Core tests and 254 Interchange tests, all
  passing without skips. Core covers dictionary serialization, lemma order,
  UID encoding and known defects. Audit has no Maven tests.
- Core production classes have major version 55. Audit and Interchange
  production classes and all compiled test classes have major version 69.
  No test classes appeared in the production JARs. The packaged Core
  consumer passed with assertions enabled on the classpath and module
  path on Java 11, 17, 21 and 25, including label fallback after changing
  locale. The initial Core install could not write the sandboxed Maven
  cache. The permitted offline install and standalone Audit build succeeded.
- Both Audit launch paths counted one untagged label, two Bulgarian labels
  and one English label. Empty Turtle gave just the heading and blank line.
  The unsupported `freedict` format returned 3.
- Compared public signatures against the previous Java 21 sources. All 339
  public member signatures in the exported package remain available. No
  RDF4J types appear. A separate named module requiring only Interchange
  resolved all twelve reader, writer and session keys, rejected the wrong TSV
  class and ran N-Quads and profile examples.
- Maven reports six filename-derived RDF4J automatic modules. Keep their JAR
  names intact and recheck module resolution on upgrades. The runtime
  path includes one SLF4J 2.0.20 provider, `slf4j-nop`. The Maven process
  also warns about its own Guava usage of `sun.misc.Unsafe`. The successful
  packaged commands had empty standard error.

### Codec and extraction evidence

- `RdfCodecTest` checks term validation, language and datatype fidelity,
  exact UTF-8 bytes through both writer APIs, graph identity, base resolution,
  abbreviation expansion, anonymous nodes, concurrent reads, scope numbering,
  syntax and encoding failures, early callbacks, caller failures and limits.
  It includes the case where Rio would report a simple object before seeing
  an unexpected fourth term.
- Ran the [W3C RDF 1.1 tests](https://github.com/w3c/rdf-tests/tree/d50a26826f57e04c356d5c30f47fc03125d2a370/rdf/rdf11)
  separately from Maven with the Java module and the test document bases.
  All 313 Turtle, 70 N-Triples and 87 N-Quads cases matched the expected
  acceptance or rejection. For 145 Turtle evaluations an independent Jena
  process compared the emitted N-Triples graph with the expected graph.
  All were isomorphic. Jena is absent from the Interchange dependency path.
- `RdfHeapCheck` ran with `-Xmx32m`. Each syntax processed 500000 statements
  from 39166670 input bytes. Each output matched the independently generated
  SHA-256 `d2ff550356e0c52bdb10aa030ea3f8bff3659c749e9bed13f260dc2db22b8d81`.
- `RdfProfileTest` checks closed settings, ordered views, nulls, missing
  paths, repeated member names and empty visits, both trace modes, base and
  configuration hashes, exact output identity and independent XML and RDF
  settings. It distinguishes late syntax, mapping, oversized JSON Lines
  and incompatible graph writes. `ReportCheck` reconciles the positions and
  totals. Repeated the default copy configuration with declaration `demo`,
  `copy` against both versions. All nine SHA-256 values matched.

```text
text 1505eba7fff6a6422adac37f5a1ad048f91e5f0736c3e418352bc6e3a8badb7c
csv 646607d728f0a6b0433c0549c1da5123d3c990a1ffa76c145624b28b2fa9f32c
tsv 25ebdf80059f67399783a93565897b500dee4de13d1a1401aa2f9c718379712c
json ed686e390e4fbce78a25d7551ef567d0a172693712ed66a6a2b42bce8e0b7e6a
jsonl 95f9511672434d78c9e8760be984d25faedc71600505cad01ea58127c3f65107
xml abe3fb837106cb90a7d6c402328302c5c942a20fbcfd5efbe75a319b50130a2f
conllu 963ad70f20b05c41117a8056517e8b6af4c6a1cd41a6b568a251634e91c683bb
hunspell-aff a40fb8ce8eb7216a187e1ce4f18ebe84b692d2e582f5f606a5d2faa47bc89e13
hunspell-dic 3d5904b7b3e9522a134d35f8bead00d0b3eadb9c32876eb1ba9116a3cfb8ae9b
```

### Documented commands

- The developer guide `Labels.java` printed `език bg` twice. The packaged
  classpath and module path produced identical help, twelve sorted formats
  and `xz` for both inspection and listing. The README N-Quads pair retained
  both graphs and round-tripped byte for byte.
- The synthetic `labels.json` profile ran against plain Turtle and ZIP
  through Java and both CLI launch paths in SUMMARY and RECORDS modes.
  Every successful run produced the exact two documented lines, one
  payload, two decoded and completed, zero filtered and two accepted.
  The CLI exited 0. An invalid base failed with status 2 before opening an
  absent source or creating destinations. Late syntax failure returned 1
  with a separate failure report and no published data. Only record mode
  identified prospective input 3. Reports omitted the source terms and base.

### Final checks

Repeated the reactor build with an isolated local Maven repository containing
Simplicity and external dependencies but no installed Lingua-BG artifacts.
Maven built Core before Audit and passed without installing Core.
`mvn -pl lingua-bg-core clean verify` and
`mvn -pl lingua-bg-audit -am clean verify` also passed.

`openspec validate add-rdf-interchange --strict` passed.
`openspec validate --all --strict` passed all 17 items.
`openspec doctor` reported a valid root and no declared references.
`git diff --check` passed.
