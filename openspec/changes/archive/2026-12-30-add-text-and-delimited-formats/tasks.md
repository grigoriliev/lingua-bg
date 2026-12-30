# Tasks

## 1. Record types and limits

- [x] 1.1 Add and document the immutable row, format keys and options in the exported package from the [design](design.md). Test defensive copying, empty strings, zero fields, nulls, invalid bounds and the exact defaults.
- [x] 1.2 Implement per-call byte and field counters and format exceptions. Test exact and exceeded limits, counter reset, one-based record numbers and diagnostics that omit input content. Document the distinction between record and traversal limits.

## 2. UTF-8 and plain text

- [x] 2.1 Implement strict UTF-8 processing and optional initial marker removal. Exercise split sequences, repeated markers, a marker-only payload, malformed and truncated bytes, unpaired surrogates and the [Bulgarian spelling scenarios](specs/text-and-delimited-formats/spec.md).
- [x] 2.2 Implement text reading and writing. Verify mixed line endings across chunks, unterminated input, empty files, blank lines, literal punctuation and rejection of embedded line breaks. Compare exact LF output for a single-use iterable.
- [x] 2.3 Document UTF-8, marker policy, stream ownership and early failure in Javadoc. Test early delivery with a guarded input, unchanged caller exceptions, no further delivery on failure and open streams on every exit.

## 3. Delimited tables

- [x] 3.1 Implement literal TSV reading and writing. Verify leading, adjacent and trailing empty fields, quotes, literal backslashes, tabs, rejected line breaks and exact output. Document the supported TSV dialect and its limits.
- [x] 3.2 Implement the CSV reader. Test EOF in every parser state, commas, doubled quotes, split CRLF inside and outside quotes, invalid quote positions, whitespace after a closing quote and an unterminated oversized input that fails before EOF.
- [x] 3.3 Implement minimal CSV quoting on output. Verify the [canonical examples](specs/text-and-delimited-formats/spec.md) byte for byte, including byte limits after escape expansion. Document the grammar, output endings and multiline record numbering.
- [x] 3.4 Run deterministic generated round trips in each dialect and independent expected-value tests for header-like rows, comments, uneven widths and duplicate spellings. Inject writer failure and confirm no further iterator requests, retained stream ownership and correct record context on codec failures.

## 4. Registration and application integration

- [x] 4.1 Add default and configured registry factories. Test both directions for every key, class mismatches and custom builder isolation against the [registry scenarios](specs/resource-interchange/spec.md).
- [x] 4.2 Connect the packaged CLI to the default factory. Update help and process assertions for the exact sorted listing, exit status and empty standard error. Retain the injected empty and custom registry tests, invalid invocations and container command behavior.
- [x] 4.3 Exercise the handlers through ResourceSource with synthetic plain, compressed and selected archive payloads. Test a missing final newline, marker reset, independent limits per payload, record 1 failure in the next member and early traversal termination. Retain a caller-side location for each callback.
- [x] 4.4 Update both READMEs, ARCHITECTURE.md, DEVELOPMENT.md and relevant OpenSpec project context. Compile a documented external named Java client using the built-ins and run it against a generated TSV archive. Verify that the existing custom registration example still works.

## 5. Integration verification

- [x] 5.1 On JDK 21 run `mvn -f lingua-bg-interchange/pom.xml clean verify` and `mvn -pl lingua-bg-interchange -am clean verify`. Check test counts, the unchanged runtime dependency tree and the sole JPMS export. Compare help, formats, inspect and list on the classpath and module path.
- [x] 5.2 With compatible Simplicity run `mvn clean verify` and the existing packaged smoke checks. Confirm unchanged Core and Audit behavior, Java targets, dictionary persistence and container traversal. Report Audit's empty test phase and environmental gaps separately.
- [x] 5.3 Reconcile the diff, CLI compatibility notice and observed results with both specification deltas. Run `openspec validate add-text-and-delimited-formats --strict` and `openspec validate --all --strict`.
