# Tasks

## 1. Reviewed input selection

- [x] 1.1 Read JAVA_STYLE.md before editing Java. Add synthetic pinned TSV and XML collections to Audit fixtures and verify SourceCollection and ResourceProfile accept them with matching digests.
- [x] 1.2 Generalize ReviewBindings and the private input strategy for one TSV column or XML texts target. Test named and positional TSV, XML recordPath and root selection, repeated selectors, unsupported formats, extra targets, language and role mismatches. Verify source verification stays inventory-only.
- [x] 1.3 Reuse all-input and both-side admission, pin reloads, ArtifactPass and exact archive checks. Test later refusals before missing files, digest drift, absent chains through compression, duplicate matching members and skipped-member corruption. Document the reviewed selector and grant matrix in the Audit README.

## 2. Streaming projections and stress coverage

- [x] 2.1 Connect ResourceProfiles.run to separate bounded data and report sinks. Test actual extraction, fragmented UTF-8, partial frames, wrong target shapes, event sequence, counts, source and output digests, missing success and sink cleanup. Verify safe failure codes and no scratch files.
- [x] 2.2 Route projected strings through StressCounts and StressCoverage with SUMMARY. Test per-member headers and reordered columns, missing cells, header-only inputs, duplicate rows, namespaces, mixed content, repeated forms, empty strings, unmatched entries, malformed XML and late errors. Check the mixed fixture yields five records and 3/4 with tracing denied.
- [x] 2.3 Add Java caller and stress command checks for exact JSON, operational errors and unchanged direct-format usage. Update Javadoc, the Audit README and a synthetic example generator. Run the documented collection example and compare the totals.

## 3. Comparison and findings

- [x] 3.1 Route ComparisonInputs through the same strategies on both sides. Test mixed legacy and projected inputs, explicit form=lemma mapping, both directions, duplicate counts and equal decisions in aggregate and both findings modes. Check restricted evidence permits aggregate and authorized TSV while refusing JSON Lines before access.
- [x] 3.2 Implement authorized RECORDS reconciliation with one pending object. Test filtered first rows, contiguous output ranges across members, ordinal resets, missing or overlapping ranges, late failure and mismatched totals. Confirm rejected runs expose no evidence or receipt.
- [x] 3.3 Carry explicit record and nullable subrecord through the observer, comparison and writer. Verify TSV record 2 with null subrecord, two forms at XML record 1 with indices 1 and 2, gaps from exclusions, malformed review links, layer positions and LIMIT on excess links or row size.
- [x] 3.4 Bind effective projected configuration to ComparisonReport. Check independent hash vectors, changed selectors on identical bytes, repeatability, unchanged legacy hashes, private reports and bundle readback. Verify missing-only TSV contains no links.
- [x] 3.5 Update comparison Javadoc, Audit README, root README, ARCHITECTURE.md and ROADMAP.md. Run the documented reviewed examples and check decisions, links, receipts and the boundary with deferred multi-field analysis.

## 4. Integration verification

- [x] 4.1 Add a generated constrained-heap projection check and document it in DEVELOPMENT.md. Run on JDK 25 with input larger than heap, verify independent totals and concurrent isolation, and repeat StressHeapCheck expecting 25000/100000 twice.
- [x] 4.2 With compatible Simplicity installed on JDK 25, run `mvn -pl lingua-bg-audit -am clean verify` and `mvn clean verify`. Run standalone `clean install` for matching Core and Interchange POMs then `mvn -f lingua-bg-audit/pom.xml clean verify`. Check Surefire counts and report empty phases and environmental failures separately.
- [x] 4.3 Regenerate the packaged runtime path and run Java and CLI smoke checks on classpath and module path. Compare new fixture output, exit codes and diagnostics, legacy stress 8/11, comparison bundles, offline verification, help, version and Turtle bg: 5. Confirm unchanged JPMS exports, signatures and Java targets.
- [x] 4.4 Review changes against every delta scenario, documentation and failure privacy. Check `git diff --check` and `openspec validate add-profile-word-observations --strict` before handoff.

## Workflow follow-up

- After implementation review, sync and archive through the project workflow. Check the resulting specs with `openspec validate --all --strict` and `openspec doctor`.
