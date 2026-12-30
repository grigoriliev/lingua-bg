# Tasks

## 1. Dependency and Java values

- [x] 1.1 Pin Gson directly in the Interchange POM and require its module without exposing parser types. Inspect the Java 21 dependency tree and module descriptor, update runtime path instructions and verify existing CLI launch tests on both paths.
- [x] 1.2 Implement and document the immutable JsonValue variants and format options from the [design](design.md). Test defensive copies, insertion order, repeated values, explicit null versus absent keys, invalid numeric tokens, invalid bounds and default document mode.
- [x] 1.3 Add strict token decoding and compact encoding for a bounded value. Test the [value and encoding scenarios](specs/json-interchange/spec.md) including escaped duplicate names, surrogate pairs, Bulgarian stress marks, malformed UTF-8, numeric spelling and the 512-character numeric limit. Document accepted values and error categories.

## 2. Bounded readers

- [x] 2.1 Implement whole-document input with validation through EOF. Test scalars, arrays as single values, whitespace, empty documents, trailing roots and truncation. Assert that an invalid document produces no callback.
- [x] 2.2 Implement JSON Lines framing. Verify CRLF split across chunks, optional final LF, a missing final terminator, escaped line breaks, blank lines, bare CR and multiple values on a line. Test termination on excess bytes before EOF.
- [x] 2.3 Implement explicit array-element input. Test nested arrays, quoted delimiters and escaped backslashes across chunks, empty slots, wrong roots, trailing commas, missing closure and trailing input. Use a guarded source to prove delivery before later elements become available.
- [x] 2.4 Exercise exact byte and depth limits on every framing mode. Document what counts toward each limit and assert format ID, reason and logical position with no source excerpts. Verify callback and underlying I/O failures retain identity.

## 3. Session writers and pipeline

- [x] 3.1 Implement document and array sessions using RecordSession. Test document cardinality, empty arrays, comma placement, no trailer on abandonment, validation before writing and failure during finish. Document output timing and partial results.
- [x] 3.2 Implement JSON Lines output and compare all three modes through iterable and session APIs. Verify expected UTF-8 bytes against independent fixtures, record order, duplicate preservation, escaped output limits and caller ownership of final flushing and closing.
- [x] 3.3 Test RecordPipeline with synthetic compressed JSON Lines members and one array destination. Check per-payload input numbering, continuous output numbering, duplicate member order and no closing bracket after late container failure. Add a runnable archive example to the module README.
- [x] 3.4 Run a fixed-heap probe with generated JSON Lines and streamed array input larger than the heap. Check early output and total counts with a discarding destination. Record the reproducible command and distinguish whole-document buffering in the documentation.

## 4. Discovery and compatibility

- [x] 4.1 Add JSON-only and combined factories with shared registration helpers. Test the [registry scenarios](specs/resource-interchange/spec.md) for ordinary and streaming typed lookup, configured options, unchanged text-only scope and isolated custom builders.
- [x] 4.2 Wire the combined defaults into the packaged CLI. Update CommandRunnerTest and CommandProcessTest to check help, the exact five-line listing, exit status and empty standard error. Retain the injected empty and custom registry checks and rejection of unsupported commands.
- [x] 4.3 Update both READMEs, ARCHITECTURE.md, DEVELOPMENT.md and the relevant OpenSpec project context. Compile a separate named Java client using the documented JSON example without requiring Gson in its source. Verify the existing text and custom registration examples still run. Update DEVELOPER_GUIDE.md and verify its JSON example and expected output against the built module on JDK 21.

## 5. Integration verification

- [x] 5.1 On JDK 21 run `mvn -f lingua-bg-interchange/pom.xml clean verify` and `mvn -pl lingua-bg-interchange -am clean verify`. Check nonzero passing tests, the sole JPMS export and classpath and module-path examples for help, formats, inspect and list.
- [x] 5.2 With compatible Simplicity run `mvn clean verify` and the existing packaged smoke checks. Confirm unchanged Core and Audit behavior, Java targets, dictionary persistence and traversal. Report Audit's empty test phase and environmental gaps separately.
- [x] 5.3 Reconcile the diff, compatibility notice and observed results with both specification deltas. Run `openspec validate add-json-interchange --strict` and `openspec validate --all --strict`.
