# Tasks

## 1. Establish the baseline and load profiles

- [x] 1.1 Reconcile the local extraction-provenance implementation and specification with the target branch. Read `JAVA_STYLE.md` and run the existing Interchange tests on JDK 21. Record the baseline results and confirm the extraction API and version 1 report used by the design are present.
- [x] 1.2 Implement immutable profile loading with the built-in JSON reader. Test borrowed stream ownership, malformed UTF-8, BOM, duplicate decoded keys, extra roots, version mismatches, byte and nesting limits at and above the boundary, and safe validation errors.
- [x] 1.3 Validate the closed option and selector grammar. Test all five formats, defaults, tightened limits, integer ranges, invalid labels, nulls, missing or unknown properties, duplicate targets, mismatched selectors and attempts to control files, code or tracing. Verify rejection occurs before resource access.
- [x] 1.4 Document the schema, limits, label rules, selector indexing and example in `lingua-bg-interchange/README.md`. Load the documented profile in a test and compare the effective settings with the design.

## 2. Project records within each payload

- [x] 2.1 Add the private per-visit lifecycle adapter. Run existing extraction tests and a regression with a stateful public transform across multiple members to confirm the public API, event order and failure positions are unchanged.
- [x] 2.2 Implement line and positional row projection to ordered JSON objects. Compare exact UTF-8 output for empty strings, leading zeros, Bulgarian stress marks, initial BOM handling, quoted multiline CSV and literal TSV. Test unused and missing columns.
- [x] 2.3 Implement named headers and end-of-payload validation. Test reordered headers in duplicate members, exact matching, empty and duplicate names, absent required names, header-only input, empty payloads and short rows.
- [x] 2.4 Implement typed JSON paths. Check the default whole array, explicit element streaming, empty arrays, JSON Lines boundaries, empty paths, numeric keys, nested indices, null, number spelling, wrong types and missing values.
- [x] 2.5 Document the mapping and header rules in the module README. Check that the worked TSV example yields the stated object with exactly one LF and no header in the data.

## 3. Expose Java execution with provenance

- [x] 3.1 Expose the typed profile runner and mode overload in the existing package. Test nested selection, duplicate visits, no matches, limits on skipped entries, borrowed destinations, alias rejection and concurrent profile reuse with different headers and sources.
- [x] 3.2 Bind the declarations and ordered projection digest to report version 1. Check against an independently hashed literal from the design. Compare key reordering, defaults, changed mappings, limits and release labels. Verify summary privacy and caller-only detail selection.
- [x] 3.3 Reconcile summary and record events for the two-member header example, failed mapping and empty payload. Test writer overflow, source, reader, report and cleanup failures for first-error propagation, correct stages, partial counts, privacy and no false success.
- [x] 3.4 Add a constrained-heap profile test with generated records larger in aggregate than the heap. Check output counts and a digest without collecting records. Include a repeated large selection exceeding the output budget and verify bounded failure.
- [x] 3.5 Update `lingua-bg-interchange/DEVELOPER_GUIDE.md` in this change with a short Java example linking to the module README for detailed format and CLI rules. Compile and run it against the built module on JDK 21 and compare the documented output and report counts.
- [x] 3.6 Update `ARCHITECTURE.md` and API documentation for profile ownership, concurrency, digest inputs and lifecycle. Compare the documented declarations and stream guarantees with the Java tests and existing report schema.

## 4. Add the extraction command

- [x] 4.1 Add strict command parsing, dispatch and help. Test missing, repeated and unknown options, invalid profiles and extra operands for status 2 and no writes. Recheck help, usage, empty and custom registries, exact packaged formats, inspect and list.
- [x] 4.2 Implement destination preflight, exclusive report creation, private data staging and no-replacement publication. Test aliasing through links and parents, occupied paths, a competing destination, late extraction errors, close failures and publication failures. Verify status, report retention, temporary cleanup and preservation of existing files.
- [x] 4.3 Compare CLI results with Java for the synthetic ZIP example under both trace modes. Check exact data bytes, equivalent configuration and totals, distinct run identities, quiet success and bounded stderr on failure with no private input reflected.
- [x] 4.4 Update the module README with syntax, exit codes, privacy and recovery instructions. Update root `README.md`, `DEVELOPMENT.md` and `openspec/config.yaml` for the new capability. Run the documented command with fresh destinations and compare files and status.

## 5. Verify integration and compatibility

- [x] 5.1 Run `mvn -f lingua-bg-interchange/pom.xml clean verify` and `mvn -pl lingua-bg-interchange -am clean verify` on JDK 21. Check that the new and existing tests actually run and record failures separately from missing prerequisites.
- [x] 5.2 With the complete runtime dependencies, run the packaged CLI on both classpath and module path and compile a separate named Java client. Compare results with the guide and existing smoke checks. Verify unchanged dependencies, JPMS exports, existing signatures and Java targets.
- [x] 5.3 With compatible Simplicity installed, run `mvn clean verify` and the Core and Audit smoke checks in `DEVELOPMENT.md`. Use the freshly installed Core for standalone Audit. Check dictionary compatibility and actual Audit metrics. Report Audit's empty test phase separately.
- [x] 5.4 Review each scenario against the implementation, tests and documentation. Run `openspec validate add-resource-profiles --strict` and `openspec validate --all --strict` and record results before handoff.
