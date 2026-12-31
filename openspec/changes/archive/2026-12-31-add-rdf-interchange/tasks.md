# Tasks

## 1. RDF model and dependency boundary

- [x] 1.1 Read `JAVA_STYLE.md` and establish a JDK 21 baseline with `mvn -f lingua-bg-interchange/pom.xml test`. Record the existing nine identifiers, CLI output, public signatures and representative non-RDF configuration digests.
- [x] 1.2 Upgrade the build and tests to JDK 25, keeping Core production at 11. Update build guidance and the developer guide check. Add the RDF4J Rio 6.1.0 dependencies used by Interchange and private JPMS requirements. Inspect Maven dependency trees and module resolution for version conflicts, duplicate providers and logging. Verify the standalone build needs neither Audit, Core nor Simplicity.
- [x] 1.3 Add immutable RDF terms, statement, format keys and validated options in the exported package. Test legal positions, default and named graphs, absolute IRIs, malformed values, plain strings, language tags, custom datatypes and lexical distinctions such as `001` versus `1`.
- [x] 1.4 Document the term model and dependency boundary in API docs and `ARCHITECTURE.md`. Check the exported API contains no RDF4J types and Audit remains unchanged.

## 2. Streaming readers and scope

- [x] 2.1 Implement per-read Rio event handling over borrowed local streams with strict UTF-8, explicit language, safe error conversion and no source lookup. Test empty input, malformed bytes, extensions outside RDF 1.1, suppressed parser diagnostics and preservation of original callback and I/O failures.
- [x] 2.2 Implement Turtle resolution and expansion. Verify caller and in-document bases, relative base changes, unresolved references, prefix reset, duplicate assertions, lists and blank property lists. Confirm changing the working directory or input filename leaves results unchanged.
- [x] 2.3 Implement bounded N-Triples and N-Quads line handling. Test comments, blank lines, missing final terminators, invalid multiline or multiple statements, relative IRIs, named and blank graphs, and an explicit graph IRI matching a default-graph sentinel.
- [x] 2.4 Implement per-document blank-node allocation. Test shared labels across lines and graphs, generated versus explicit labels, repeated member names, separate reads and concurrent registry reuse with independent scopes.
- [x] 2.5 Enforce expanded statement byte limits, source line and token budgets, Turtle nesting, resolved base and cumulative prefix limits. Check exact and one-over cases, gated early delivery and late syntax failures at the next attempted statement position.
- [x] 2.6 Document the accepted RDF 1.1 syntax, local-only resolution, stream ownership, scope and limits in `lingua-bg-interchange/README.md`. Compare the documented Turtle and N-Quads fixtures with reader results.

## 3. Writers and discovery

- [x] 3.1 Implement bounded deterministic output and session scope numbering. Compare exact UTF-8 and LF bytes across both writer APIs and all formats for default-graph statements. Check escaping, empty streams, duplicates, language literals, arbitrary datatypes and blank-node renaming.
- [x] 3.2 Test one writer across separate documents, interleaved scopes, the scope ceiling and iteration failures. Confirm named graphs survive N-Quads and fail before emission to Turtle and N-Triples. Check one-pass iteration, immediate output, no flush or close and preservation of primary failures.
- [x] 3.3 Register default and configured RDF-only and combined factories. Extend `BuiltInFormatsTest`, `CommandRunnerTest` and `CommandProcessTest` to verify twelve sorted identifiers, exact help, typed lookup, unchanged family registries and custom registration. Confirm unrelated commands remain quiet.
- [x] 3.4 Update `lingua-bg-interchange/DEVELOPER_GUIDE.md` in this change with a short Java round-trip example linking to the detailed format and CLI rules in the module README. Run it against the built module on JDK 25 and compare the documented output.
- [x] 3.5 Update root `README.md`, `DEVELOPMENT.md` and `openspec/config.yaml`. Compare discovery notices, runtime dependencies and launch instructions with the built artifact.

## 4. Extraction, profiles and provenance

- [x] 4.1 Add the independent XML and RDF configuration carrier and extraction overload. Recompile existing clients, check prior overloads and codec record components, and verify independent reader and writer budgets across mixed-format transfers.
- [x] 4.2 Implement the closed version 1 profile grammar and ordered statement view. Test valid and misplaced settings, typed and nullable fields, complete views, missing paths, unsupported selectors and rejection before source access.
- [x] 4.3 Integrate RDF settings and payload-scoped projected identifiers into extraction. Independently recompute the base and configuration digests, verify source versus caller base changes, inspect privacy in both modes and compare all prior format digests with baseline values.
- [x] 4.4 Reconcile duplicate statements, skipped comments, repeated archive members and zero-record payloads with record events, positions and totals. Test late read, missing path, oversized JSON Lines, incompatible graph output, failure reporting and exact framed output identity.
- [x] 4.5 Run the synthetic Bulgarian profile through Java and `extract` on plain and archived input with both trace modes. Compare data bytes, report counts, status 0 on success, status 2 for invalid profiles and status 1 with no published data on late failure.
- [x] 4.6 Add a constrained-heap check with generated sources larger than the heap, many distinct IRIs, labels and datatype names. Verify counts and incremental output digests without collecting records. Document the repeatable command and heap size in `DEVELOPMENT.md`.
- [x] 4.7 Document the statement view, scope, profile commands, privacy and precise output in the module README. Link these from the developer guide and run the documented examples on fresh destinations to confirm results.

## 5. Integration and compatibility

- [x] 5.1 Run `mvn -f lingua-bg-interchange/pom.xml clean verify` and `mvn -pl lingua-bg-interchange -am clean verify` on JDK 25. Confirm the new and existing test suites run and record counts and failures.
- [x] 5.2 Check packaged classpath and module-path launchers with the complete runtime dependencies. Compare help, formats, inspect, list and extract. Compile and run a separate named Java client and verify prior signatures, JPMS exports and Java targets.
- [x] 5.3 Run `mvn clean verify` with compatible Simplicity installed. Exercise Core and Audit smoke checks from `DEVELOPMENT.md`, reinstalling Core before standalone Audit. Check production and test class versions, dictionary compatibility and actual Turtle label metrics. Distinguish missing prerequisites and Audit's empty test phase from failures.
- [x] 5.4 Reconcile each scenario with implementation evidence and public documentation. Record the results of `openspec validate add-rdf-interchange --strict` and `openspec validate --all --strict`.
