# Tasks

## 1. Line records and input framing

- [x] 1.1 Read `JAVA_STYLE.md` and establish the six-format baseline on JDK 21 with `mvn -f lingua-bg-interchange/pom.xml test`. Record existing registry descriptors, CLI snapshots and representative configuration digests.
- [x] 1.2 Add the two typed keys, immutable dictionary and affix variants, accessors and construction factories in the existing exported package. Test raw line fidelity, unsupported combinations, repeated values and construction from decoded word fields.
- [x] 1.3 Implement shared per-read framing using strict UTF-8 and the text byte and BOM options. Test LF, CRLF, EOF, bare CR, empty lines, malformed encoding, marker rejection and opt-in stripping, exact multibyte limits and early failure on oversized unterminated input.
- [x] 1.4 Document the role and line contracts in API docs and `lingua-bg-interchange/README.md`. Compare the documented defaults and diagnostic fields with tests for both format IDs.

## 2. Dictionary and affix readers

- [x] 2.1 Implement per-payload dictionary count handling. Test zero, leading zeros, overestimates, underestimates, numeric words, missing or malformed counts and overflow. Check that very large valid estimates cause no proportional allocation.
- [x] 2.2 Parse dictionary entries and blanks. Check escaped and leading slashes, literal hashes, phrases, combining marks, duplicates, numeric flags, repeated morphology tags, tab-separated aliases, nulls and malformed separators against the expected raw and decoded fields.
- [x] 2.3 Classify affix lines and preserve argument tails. Test indented comments, blanks, UTF-8 and unsupported SET declarations, FLAG, AF, AM, unknown directives, inline hashes and repeated records without companion access.
- [x] 2.4 Implement counted prefix and suffix classes. Cover matching and mismatched flags, zero and excessive counts, comments, continuation flags, optional conditions, morphology and truncated blocks. Verify the exact failure line and no state transfer between members.
- [x] 2.5 Verify immediate callback delivery with a gated stream, independent concurrent reads and failure propagation with borrowed streams. Document the supported subset and ambiguous dictionary separators in the module README and cross-check examples with the reader tests.

## 3. Java output and discovery

- [x] 3.1 Implement bounded session writers and single-pass iterable output for both roles. Compare exact LF bytes and read-back values for escaped entries, homonyms, unknown directives, class headers, rules and layout lines. Verify each validated acceptance writes immediately.
- [x] 3.2 Check writer state and error handling with absent and duplicate dictionary headers, stale estimates, count-only dictionaries, incomplete rule classes, invalid records, encoding and limit failures. Assert no rejected line is emitted and abandoned sessions append nothing.
- [x] 3.3 Test iterator and stream failures, session cleanup, output numbering, lack of seeking or replay and caller-owned flushing and closing. Verify a second dictionary header in one session fails without modifying prior lines.
- [x] 3.4 Register both formats in the Hunspell and combined factories. Update help, `BuiltInFormatsTest`, `CommandRunnerTest` and `CommandProcessTest`. Check eight sorted identifiers, exact typed lookup, both writer directions, wrong-class rejection, unchanged family registries and custom registration.
- [x] 3.5 Update `lingua-bg-interchange/DEVELOPER_GUIDE.md` in the same change with a short Java round-trip example linking to the detailed format and CLI rules in `lingua-bg-interchange/README.md`. Run the example against the built module on JDK 21 and compare the documented output.
- [x] 3.6 Update root `README.md`, `ARCHITECTURE.md`, `DEVELOPMENT.md` and `openspec/config.yaml`. Compare the discovery compatibility notice, registration scope and launch instructions with the packaged output.

## 4. Profiles, CLI and provenance

- [x] 4.1 Enable both input roles in the version 1 profile loader. Test defaults, lowered limits, valid paths, forbidden settings and invalid selectors. Check static failures precede resource access and CLI destination creation.
- [x] 4.2 Implement ordered JSON views and filter count and layout records before mapping. Test empty paths, exact field order, explicit nulls, unknown keys, duplicate words, heterogeneous affix lines and expanded JSON Lines writer limits.
- [x] 4.3 Exercise direct extraction and profile reports with both roles. Check configuration and projection digests independently, ignored settings, repeated members, physical line positions, filter ranges, summary privacy and read, transform, write and finish failures. Compare existing format digests with the baseline.
- [x] 4.4 Run both synthetic profiles from the design against plain files and exact ZIP members via Java and the packaged CLI. Check equivalent data, expected totals and distinct reports in both detail modes. Verify status 2 for invalid profiles and status 1 with no published data after late failures.
- [x] 4.5 Test independent reads with a missing or changed companion, nested compressed members, duplicate names and separate payload state. Confirm selection and traversal limits still apply and no automatic sibling lookup occurs.
- [x] 4.6 Add a constrained-heap check over generated inputs exceeding the heap in aggregate. Verify incremental counts and output digests without retaining the corpus. Document a repeatable JDK 21 command and heap size in `DEVELOPMENT.md`.
- [x] 4.7 Document both archive profiles, trace privacy, CLI commands and expected JSON Lines in the module README. Link them from the developer guide and run the documented commands on fresh destinations to confirm the examples.

## 5. Integration and compatibility

- [x] 5.1 Run `mvn -f lingua-bg-interchange/pom.xml clean verify` and `mvn -pl lingua-bg-interchange -am clean verify` on JDK 21. Confirm the new and existing tests execute and record counts and failures.
- [x] 5.2 Check classpath and module-path launchers with the full runtime dependencies. Compare help, formats, inspect, list and extract. Compile and run a separate named Java client and verify unchanged prior signatures, JPMS exports, dependencies and class file targets.
- [x] 5.3 Run `mvn clean verify` with compatible Simplicity installed. Exercise Core and Audit smoke checks from `DEVELOPMENT.md`, reinstalling Core before standalone Audit. Check dictionary compatibility and Audit metrics. Distinguish missing prerequisites and Audit's empty test phase from failures.
- [x] 5.4 Reconcile all scenarios with implementation, documentation and verification evidence. Record the results of `openspec validate add-hunspell-support --strict` and `openspec validate --all --strict`.
