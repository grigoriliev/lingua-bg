# Tasks

## 1. Session lifecycle and direct transfer

- [x] 1.1 Implement and document the exported record session state transitions in the [design](design.md). Use a synthetic writer with a visible trailer to test explicit finish, abandonment, terminal-state rejection and idempotent cleanup, including failed cleanup.
- [x] 1.2 Add the producer, streaming writer subtype, default iterable bridge and direct pipeline driver. Test single-use and failing iterators, empty production, one session per operation and unchanged caller ownership with streams that detect flush and close.
- [x] 1.3 Inject opening, input, acceptance, finish and cleanup failures. Check exception identity, suppression order, no source invocation on open failure and no successful finalization after processing failure. Document partial output and provider cleanup obligations.

## 2. Transformation and discovery

- [x] 2.1 Add the typed transform and composition API with Javadoc on callback lifetime. Test filtering, mapping, expansion, duplicate Bulgarian strings and a downstream failure in the middle of one expansion using the [pipeline scenarios](specs/streaming-record-pipeline/spec.md).
- [x] 2.2 Verify immediate delivery with a guarded producer and thread assertions. In a separate JVM with a fixed small heap, stream distinct synthetic records whose aggregate size exceeds that heap into a counting destination. Verify the count and document the repeatable command.
- [x] 2.3 Implement and document typed streaming lookup in the existing registry. Exercise ordinary writer lambdas, custom session providers, unknown keys, class mismatches, reader-only entries and duplicate registration against the [registry delta](specs/resource-interchange/spec.md). Assert snapshot and descriptor compatibility.

## 3. Built-in codecs and containers

- [x] 3.1 Refactor TextRecordWriter to share one record encoder across both paths and register streaming writers in both TextFormats factories. Compare text, CSV and TSV outputs with independent expected byte fixtures and the existing iterable tests. Check empty output, immediate LF delivery and caller stream ownership.
- [x] 3.2 Exercise the [diagnostic scenarios](specs/text-and-delimited-formats/spec.md) with configured byte and field limits, malformed input, an unrepresentable TSV field, filtering, expansion and partial destination failure. Check fresh session numbering and exact format, reason and record position.
- [x] 3.3 Drive one pipeline across synthetic selected archive members, including duplicate names and an unterminated first payload. Assert input numbering restarts per payload and output numbering continues across members. Induce a failure in a later unselected member and verify no final trailer and no retained payload stream.
- [x] 3.4 Document both pipeline examples and the legacy writer fallback in the Interchange README. Update the architecture and development notes. Compile and run the examples as an external named Java module using synthetic data, then verify the existing custom registration example still runs.

## 4. Integration verification

- [x] 4.1 On JDK 21 run `mvn -f lingua-bg-interchange/pom.xml clean verify` and `mvn -pl lingua-bg-interchange -am clean verify`. Confirm nonzero test counts, the existing sole export and an unchanged runtime dependency tree. Verify help, formats, inspect and list on the classpath and module path.
- [x] 4.2 With compatible Simplicity run `mvn clean verify` and the documented packaged smoke checks. Review the diff for changes to Core IDs, grammar, persistence, lemma ordering and Audit behavior. Report Audit's empty test phase and environmental gaps separately.
- [x] 4.3 Reconcile the implementation and documentation with all three spec deltas. Run `openspec validate add-streaming-record-pipeline --strict` and `openspec validate --all --strict`.
