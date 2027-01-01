# Tasks

## 1. Reviewed mappings

- [x] 1.1 Read JAVA_STYLE.md and extend Audit CollectionFixture with synthetic TSV and XML reviews. Verify all collection pins and profile loads, including a four-column TSV with maxFields 4 and an entry with two forms.
- [x] 1.2 Add profiling admission to ReviewBindings. Test exact ordered targets, language, selector restrictions, distinct TSV columns, width, qualifier dependencies and rejection of unsupported formats before artifact access. Confirm existing single-role checks still pass.
- [x] 1.3 Check PROCESS and TRANSFORM per target in memory without record evidence. Test later denial before a missing first artifact and success without retention, comparison or tracing. Document the grants and target table in the Audit README.

## 2. Units and evidence

- [x] 2.1 Implement per-record typed observations and independent XML expansion. Assert the two-analysis, one-spelling example, duplicate and absent forms, blank roles, repeated senses and separate exact keys for whitespace, stress and case.
- [x] 2.2 Implement checked per-input spelling limits. Test duplicates at capacity, each limit exceeded independently, arithmetic overflow and independent inputs. Document the limits and exact spelling rule in the Audit README.
- [x] 2.3 Implement measured and unmeasured annotation counts. Test all target families, absent mappings, header-only input, qualifier conflicts and the spec's four frequency cases. Verify each eligible partition and document parent units and qualifier assumptions.
- [x] 2.4 Reuse StressCounts per form and check the seven mixed form candidates against every exclusion and both eligible dispositions. Verify stress alone never implies pronunciation.

## 3. Extraction and Java results

- [x] 3.1 Connect SUMMARY projection through bounded sinks and verify source, sequence, terminal counts, configuration and output bytes. Inject mismatches and rerun ProjectionRunTest and ProjectionComparisonTest to check existing RECORDS links.
- [x] 3.2 Implement safe failure progress. Test a malformed read, short and wide rows, missing header, malformed trailing XML, missing terminal report and late archive failure. Assert decoded versus completed, unknown unread count, preserved LIMIT and no private evidence or partial results.
- [x] 3.3 Integrate whole-file passes, exact archive selection and cleanup with LexicalFeatureCoverage.profile. Test repeated members, relocation, changed unselected bytes, final drift, concurrent attempts and a later failed input. Check closure and absence of scratch files.
- [x] 3.4 Document immutable results, checked failure and ownership in Javadoc and architecture. Compile an external Java caller on both paths and verify the Audit README example against the synthetic fixtures without exposing Interchange types.
- [x] 3.5 Add a small-heap probe with repeated TSV and XML records exceeding heap in aggregate. Check independent totals, document the command and expected output in DEVELOPMENT.md and run it on JDK 25.

## 4. Aggregate CLI

- [x] 4.1 Add leading profile dispatch, strict local arguments and deterministic version 1 JSON. Test exact streams, LF, ordering, nulls and statuses 0, 1 and 2 on classpath and module path against Java results. Check failure output for private fixture text.
- [x] 4.2 Add a reproducible example to Audit example.py and document the command and both result shapes in the Audit README. Link from README.md and update ROADMAP.md with measured units and deferred adapters. Run the example on both packaged launch paths and compare output.

## 5. Integration and compatibility

- [x] 5.1 Confirm JDK 25 and compatible Simplicity, run `mvn -pl lingua-bg-audit -am clean verify` and `mvn clean verify`. Check Surefire counts and report empty test phases separately from environmental failures.
- [x] 5.2 Run `mvn -f lingua-bg-core/pom.xml clean install`, `mvn -f lingua-bg-interchange/pom.xml clean install` and `mvn -f lingua-bg-audit/pom.xml clean verify`. Verify runtime paths, unchanged module exports and Java 11 Core versus Java 25 Audit and Interchange.
- [x] 5.3 Repeat DEVELOPMENT.md Audit smoke checks on both paths for help, version, source verification, stress, comparison, reviewed projections and Turtle bg: 5. Run the stress and projection heap probes and check prior outputs.
- [x] 5.4 Review the diff against every scenario, public signatures, permissions, CLI output and docs. Confirm no Core dictionary or Interchange contracts changed. Record verification evidence and run `openspec validate profile-lexical-features --strict`.

## Verification evidence

- Java 25.0.5.1 and Maven 3.9.9 with Simplicity 0.1.0-SNAPSHOT passed the Audit reactor and full root clean verifies. Standalone Core and Interchange clean installs followed by standalone Audit clean verify passed with the same counts. Surefire ran 46 Core, 254 Interchange and 168 Audit tests with zero failures, errors or skips.
- An early Audit-only test filter selected no Core tests. A first full run stalled under memory pressure and was stopped. Successful clean runs used 144 MiB for Maven and 448 MiB for Surefire with Serial GC. Every module ran tests in the final builds.
- Checked all production classes for major 55 in Core and 69 in Audit and Interchange. All test classes had major 69. Each JAR exported only its namesake package. The external caller compiled and ran on both paths. Public profiler signatures use only Audit and JDK types.
- The packaged classpath and module-path examples produced identical 1571-byte profile output. Verified the documented inventory and configuration hashes, runtime JAR hashes, independent attempts, drift and tamper failures, stress fractions, both comparison directions, occurrence links, receipts, help, version and Turtle bg: 5.
- With 32 MiB the stress probe printed 25000/100000 twice, projection printed 10000/40000 and 50000/80000, and profiling printed tsv 40000 2 and xml 80000 3.
- Reviewed the delta scenarios, including later denial, strict width, exact spelling limits, independent XML selections, qualifier conflicts and failure privacy. No Core, Interchange, POM or module descriptor changes. Git whitespace checks and strict OpenSpec validation passed.
