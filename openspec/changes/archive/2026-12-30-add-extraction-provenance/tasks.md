# Tasks

## 1. Request and report contract

- [x] 1.1 Add immutable request, declaration, reporting mode and summary types in the existing exported package. Document stable input, independent destinations and transform obligations in Javadoc. Test default SUMMARY, explicit RECORDS, invalid labels, missing typed keys and identical stream arguments before any I/O.
- [x] 1.2 Implement the [version 1 event layout](design.md#report-version-1) through the existing JSON Lines session. Document required fields, nullability, event ordering and completion checks in the module README. Check exact UTF-8 fixtures for both modes with controlled run IDs and times.
- [x] 1.3 Add an independent test helper that parses the emitted events and reconciles sequences, IDs, totals and ranges. Verify it rejects truncated, mixed, missing-terminal and post-terminal fixtures. Include a failed run and a valid zero-record run.
- [x] 1.4 Build the settings descriptor from the options actually used to resolve each codec. Test unknown metadata as null, independent input and output JSON modes and a fixed configuration digest against manually specified compact bytes. Vary only the run ID, timestamps and report detail, then vary selectors, options and transform revision.

## 2. Source and destination identity

- [x] 2.1 Hash the original file in a bounded sequential pass and check stable attributes before and after hashing and at traversal completion. Verify independent SHA-256 and length for plain, compressed and seekable ZIP files including unselected members. Exercise missing files and controlled source changes.
- [x] 2.2 Measure only data-stream bytes including final framing. Compare output digests and lengths with independent fixtures for text, CSV, TSV, JSON document, JSON array and JSON Lines, including empty sequences where supported. Verify no final output identity on failure.
- [x] 2.3 Document the configuration serialization order, source immutability assumption, extra input pass and byte boundaries. Check the documented example hashes with a separate digest calculation and assert caller streams are neither flushed nor closed.

## 3. Extraction and record lineage

- [x] 3.1 Connect one producer spanning the whole ResourceSource visit to one data session with the existing pipeline. Compare data against uninstrumented calls in both modes using synthetic Bulgarian records with duplicates, combining accents, empty fields and multiline CSV.
- [x] 3.2 Implement selected payload positions, one-based local input positions and session-wide output ranges. Reconcile all [lineage scenarios](specs/extraction-provenance/spec.md), including repeated archive names, empty payloads, element-mode JSON, filters and expansions.
- [x] 3.3 Add a fixed-heap probe with generated inputs and discarding data and report destinations. Verify totals and early event delivery in both modes. Document the repeatable probe command and memory boundaries in DEVELOPMENT.md.
- [x] 3.4 Update lingua-bg-interchange/DEVELOPER_GUIDE.md with a short synthetic extraction example linked to the detailed README rules. Run it against the built module on JDK 21 and check the documented output, including stable totals and ranges separately from variable run fields.

## 4. Failure and disclosure controls

- [x] 4.1 Track the first failing stage and safe reason codes. Test a malformed second payload, interrupted expansion, partial output write, deferred JSON document emission, late archive failure and finish or cleanup errors. Assert exception identity, accurate partial counters, no stale locations and no false success.
- [x] 4.2 Inject report failures during the start, record and terminal writes. Verify immediate stop, no second terminal attempt and original-error preservation when failure reporting also fails. Explain incomplete report handling and caller-side close failures in the README.
- [x] 4.3 Use distinct sentinel strings for record values, root paths, nested member names, selectors and exception messages. Inspect raw and parsed report output in both modes and assert no leakage. Document residual disclosure risks of hashes, order and caller-supplied labels.

## 5. Integration verification

- [x] 5.1 Update README.md, ARCHITECTURE.md and relevant OpenSpec project context. Compile a separate named Java client against the packaged module. Check no new exports or dependencies and unchanged registry discovery, help, inspect and list on the classpath and module path.
- [x] 5.2 On JDK 21 run `mvn -f lingua-bg-interchange/pom.xml clean verify` and `mvn -pl lingua-bg-interchange -am clean verify`. With compatible Simplicity run `mvn clean verify` and the existing packaged smoke checks. Record nonzero Interchange test counts, Audit's empty test phase and environmental gaps separately.
- [x] 5.3 Reconcile the diff, guide output and scenario results with the proposal. Review unchanged stream ownership, CLI behavior, Core IDs, lemma order and persistence. Run `openspec validate add-extraction-provenance --strict` and `openspec validate --all --strict`.

## Verification results

- JDK 21.0.13.1 and Maven 3.9.9 passed standalone, selected reactor and full reactor clean verification. Each ran 151 Interchange tests including 20 extraction tests. The full build ran 33 Core tests. Audit had no automated tests.
- The system Java 21 runtime lacked javac. Repeating with a full local JDK 21 resolved the compiler failure. No outstanding environment gaps.
- Packaged Core checks passed on Java 11 and 21. Audit sample and empty Turtle counts and the unsupported format exit status passed on both launch paths.
- Interchange help, formats, inspect and list matched across launch paths with empty stderr. Named clients, developer guide examples and the three heap probes passed. With 16 MiB the extraction probe processed 32000 records in each mode. The guide produced 2 completed, 1 filtered and 2 accepted with ranges (null, 0) and (1, 2).
