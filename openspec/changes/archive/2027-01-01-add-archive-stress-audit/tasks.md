# Tasks

## 1. Core integration and occurrence counting

- [x] 1.1 Read JAVA_STYLE.md, check the working tree and JDK 25, install compatible Simplicity and add Audit's private Core requirement. Update ARCHITECTURE.md and verify resolution with `mvn -pl lingua-bg-audit -am clean verify` and the module descriptor.
- [x] 1.2 Implement internal form classification and checked counters with BulgarianStress.analyze. Test every disposition, the accounting identities, grave i equivalents, embedded grave, decomposed й, attached marks, whitespace, hyphens, mixed scripts, malformed plus valid positions, duplicates, multiple review and zero eligible. Record the policy and fixture expectations in Audit documentation.

## 2. Direct files and archives

- [x] 2.1 Implement StressCoverage's direct API, immutable result and bounded errors. Document argument, fraction and ownership contracts in Javadoc. Verify a separate caller reads text A as 5/6 and dictionary B as 3/5 both plain and zipped, including exact header and exclusion counts.
- [x] 2.2 Drive typed readers from one ResourceSource.visit per input. Test nested and compressed selections, duplicate names with distinct positions, fresh headers, blanks, escaped words, ignored flags, morphology and companion affixes. Check a single decoding pass across counters.
- [x] 2.3 Test empty text, header-only dictionaries, missing files and selectors, omitted archive chains, invalid UTF-8, invalid headers, oversized records, skipped limits and late checksum failures. Assert cleanup, bounded codes and no partial results, causes or sensitive diagnostics.
- [x] 2.4 Add a generated heap probe and document the command in DEVELOPMENT.md. Run plain and ZIP cases with more than 32 MiB of distinct Bulgarian forms under `-Xmx32m`, compare independent totals and test concurrent calls for isolation.

## 3. Reviewed collections

- [x] 3.1 Factor shared metadata checks without changing source verification. Add the collection overload and form-specific authorization. Test exact targets, language, selectors, profile pins, rights, denied transformation before artifact access and successful counting with record evidence forbidden. Rerun ReviewBindingsTest and VerificationTest.
- [x] 3.2 Apply pinned settings and whole-file checks around the same counting pass. Verify BOM and record limits, relocation, combined 8/11, no unrelated file access, changed unselected bytes, late drift and failed replay after prior success. Assert no data files or record evidence escape.
- [x] 3.3 Add a synthetic reviewed form fixture separate from the lemma example. Document permissions, stability and aggregate-only output in the Audit README and Javadoc. Extend the external caller and run both APIs on both launch paths with only Audit required by the named client.

## 4. Explicit CLI

- [x] 4.1 Add leading stress dispatch and exact JSON, usage and failure framing. Extend Launch-based tests on both paths for both modes, repeated members, null coverage, refusal, invalid syntax, missing matches and late failure. Assert stdout, stderr and statuses 0, 1 and 2.
- [x] 4.2 Run AuditCallerTest, AuditCliTest and SourceCommandTest. Check the original registry, help, version, unknown selections, source verify and default Turtle output including `bg: 5`.
- [x] 4.3 Update the root and Audit READMEs, ROADMAP.md and DEVELOPMENT.md with A3 scope, exclusion precedence, both CLI modes and runnable examples. Compare exact documented Java and CLI results against the generated fixtures.

## 5. Integration and compatibility

- [x] 5.1 Run `mvn clean verify` and `mvn -pl lingua-bg-audit -am clean verify`. Then run `mvn -f lingua-bg-core/pom.xml clean install`, `mvn -f lingua-bg-interchange/pom.xml clean install` and `mvn -f lingua-bg-audit/pom.xml clean verify`. Record test totals and identify empty phases or environmental failures separately.
- [x] 5.2 Regenerate runtime paths and repeat packaged JDK 25 caller and CLI checks for A3, offline verification and Turtle on both paths. Inspect JAR contents, exports and class versions 55 for Core and 69 for Audit and Interchange. Confirm unchanged Core dictionary, UID, ordering and persistence suites.
- [x] 5.3 Review the diff, documentation and evidence against each scenario. Run `openspec validate add-archive-stress-audit --strict` and record results before sync or archive.
