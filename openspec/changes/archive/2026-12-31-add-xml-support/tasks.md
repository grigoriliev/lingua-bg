# Tasks

## 1. XML contracts and bounded serialization

- [x] 1.1 Read `JAVA_STYLE.md` and establish a JDK 21 baseline with `mvn -f lingua-bg-interchange/pom.xml test`. Record the eight-format discovery output, existing extraction signatures and representative non-XML configuration digests.
- [x] 1.2 Add the pinned streaming parser dependency and non-transitive parser and `java.xml` requirements, XML key, immutable names, element content model and options. Verify defensive copies, prefix-independent equality, namespace distinctions, duplicate children, text coalescing, option bounds and the unchanged exported package.
- [x] 1.3 Implement shared XML 1.0 name validation, escaping, deterministic namespace assignment and byte counting. Test reserved names, supplementary characters, combining marks, control characters, malformed UTF-16, attribute ordering, significant whitespace and the nine-byte example in the spec.
- [x] 1.4 Implement single-document and wrapped iterable and session writers. Assert byte equality, zero and multiple element handling, end-tag timing, depth including wrappers, item and byte limits, abandonment, failure propagation and borrowed stream ownership.
- [x] 1.5 Document the value model and serialization contract in API docs and `lingua-bg-interchange/README.md`. Compare the documented examples with exact writer bytes and verify well-formed output using an independent parser.

## 2. Local streaming reader

- [x] 2.1 Implement per-read UTF-8 framing and hardened namespace-aware streaming parser configuration with bounded name retention. Exercise BOM and declaration handling, invalid bytes, incompatible encodings, unsupported versions and fail-closed configuration. Verify parser diagnostics never escape to stderr.
- [x] 2.2 Test DTD and entity rejection, inert includes, schema hints and stylesheet instructions with synthetic fixtures and instrumented access checks. Assert no secondary file or network lookup and no raw identifiers in diagnostics.
- [x] 2.3 Enforce parser and record budgets incrementally, including oversized skipped tags, comments, CDATA, quoted attributes, deep nesting and chunk-split delimiters. Test exact and one-over limits and confirm overlong unterminated constructs fail before the full source is consumed.
- [x] 2.4 Implement document mode and exact absolute path mode. Test withheld input, first delivery before EOF, alternate prefixes, default namespace changes, empty selections, repeated elements, wrong depths, root selection, malformed tails and reset across archive visits.
- [x] 2.5 Register the XML-only factory. Round-trip a detached subtree with inherited namespace declarations, mixed content and parsed whitespace. Check concurrent reuse, callback exceptions, underlying I/O errors, safe one-based diagnostics and no flushing or closing of caller streams.
- [x] 2.6 Document input restrictions, depth and size accounting, selection semantics and context loss in the module README. Update `lingua-bg-interchange/DEVELOPER_GUIDE.md` in the same change with a short Java round-trip example linking to the detailed rules. Run it against the built module on JDK 21 and compare the documented output.

## 3. Combined registry and provenance

- [x] 3.1 Register XML in default and configured combined factories and update CLI help. Extend `BuiltInFormatsTest`, `CommandRunnerTest` and `CommandProcessTest` for the nine sorted identifiers, exact direction listing, wrong classes and isolated family and custom registries.
- [x] 3.2 Add the XML-aware extraction overload and pass effective options into lookup and reporting. Compile existing clients using the current constructors and record components. Compare default calls with explicit defaults and independently configure XML input and output.
- [x] 3.3 Encode the version 1 XML settings and private path and wrapper hashes. Verify the digest from independent compact JSON fixtures and check sensitivity to effective options, prefix equivalence, redaction and unchanged settings for all earlier formats.
- [x] 3.4 Reconcile lineage across archive members with multiple, zero and single matches. Test default and wrapped output byte identity, late read errors, failure on empty document finish and interrupted writes. Check both report modes and first-error propagation.
- [x] 3.5 Update root `README.md`, `ARCHITECTURE.md`, `DEVELOPMENT.md`, `openspec/config.yaml` and the module README. Verify discovery, the parser and `java.xml` runtime requirements, private settings and output framing against the built artifact.

## 4. XML resource profiles and CLI

- [x] 4.1 Extend the closed version 1 loader with XML reader settings, path validation and exactly one selector per field. Test invalid names, empty record paths, limits, disallowed parser controls, misplaced settings and rejection of `texts` for other formats before source access.
- [x] 4.2 Implement the ordered recursive XML view and relative text collections. Compare exact JSON Lines for qualified attributes, mixed content, empty nodes, repeated forms, missing collections, whitespace, duplicate values, inaccessible paths and independently exceeded JSON writer budgets.
- [x] 4.3 Exercise the synthetic Bulgarian example with Java and `extract` on plain and archived input. Compare data bytes and totals in document and streaming modes, with and without `--records`. Test successful empty results, status 2 for invalid profiles and status 1 with no published data on late failure.
- [x] 4.4 Add a constrained-heap check over generated XML larger than the heap. Cover many selected and skipped siblings, at least 500000 distinct skipped names and concurrent profile reuse. Verify counts and incremental digest without retaining the corpus. Document a repeatable JDK 21 command and heap size in `DEVELOPMENT.md`.
- [x] 4.5 Document profile grammar, CLI commands, trace privacy and both outputs in the module README. Link to the detailed CLI and format rules from the developer guide. Run the documented examples on fresh destinations and check the data and reports.

## 5. Integration and compatibility

- [x] 5.1 Run `mvn -f lingua-bg-interchange/pom.xml clean verify` and `mvn -pl lingua-bg-interchange -am clean verify` on JDK 21. Confirm the XML and existing test suites run and record counts and failures.
- [x] 5.2 Run packaged CLI checks on the classpath and module path with all runtime dependencies. Compare help, formats, inspect, list and extract. Compile and run a separate named Java client and verify no new public parser dependency, unchanged existing signatures and expected Java targets.
- [x] 5.3 Run `mvn clean verify` with compatible Simplicity installed. Exercise Core and Audit smoke checks from `DEVELOPMENT.md`, reinstalling Core before standalone Audit. Check dictionary compatibility and actual Audit metrics. Report missing prerequisites and Audit's empty test phase separately.
- [x] 5.4 Reconcile each scenario with implementation evidence and public documentation. Record results for `openspec validate add-xml-support --strict` and `openspec validate --all --strict`.
