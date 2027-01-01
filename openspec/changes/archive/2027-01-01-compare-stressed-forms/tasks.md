# Tasks

## 1. Input selection and authorization

- [x] 1.1 Read JAVA_STYLE.md. Define immutable comparison inputs, mapping, limits and modes in Audit with Javadoc. Test option snapshots, positive bounds and rejection of missing language, incompatible roles and unsupported projections.
- [x] 1.2 Extend ReviewBindings for comparison. Add independently pinned synthetic A and B fixtures. Test mixed and reviewed sides, shared IDs, mapped original fields, later refusal before earlier missing data, A3-only grants, retention, trace and record restrictions. Document the operation matrix in the Audit README.
- [x] 1.3 Reuse whole-file and stability checks for direct and reviewed files. Test all hashes before decoding, changed skipped bytes, relocation, duplicate nested members, selection errors and owned file cleanup.

## 2. Grouping and directional decisions

- [x] 2.1 Share synchronous classification between StressCounts and the comparison collector. Run StressCountsTest, StressInputTest and ReviewedStressTest to verify unchanged A3 totals and exclusions. Document the two memory models in ARCHITECTURE.md.
- [x] 2.2 Implement checked group and pattern counts and directional summaries. Test both roadmap directions, added B variant, mixed unmarked and marked evidence, acute/grave equivalence, case, malformed and multi-position forms, duplicates and empty sides. Verify decision counts sum to marked origin keys.
- [x] 2.3 Enforce comparison budgets before retention. Test exact and exceeded limits for groups, patterns, spellings, text, positions and repeated links, checked overflow and concurrent request isolation. Document defaults and failure codes.

## 3. Findings and completion

- [x] 3.1 Stream JSON Lines decisions and malformed reviews through Interchange. Compare exact repeated output bytes and resolve both планина links to A records 5 and 6. Test dictionary header and layout numbering, nested duplicate names, pattern order, review indices and encoded row limits.
- [x] 3.2 Stream missing-only TSV. Assert exact bytes for each direction, multiple variants, duplicate collapse and empty output. Verify the TSV and aggregate paths collect no record links.
- [x] 3.3 Write the private report and completion receipt, verify closed bytes and expose recheck. Test per-side pins, mapping and policy versions, changed selection hashes, identical bytes under distinct reviews and tampered files. Document both formats and recheck in the Audit README.
- [x] 3.4 Inject malformed tails, archive corruption and write, finish, close, readback and receipt failures. Check existing directories, symlink rejection and competing runs. Assert no valid new completion on failure and scan outputs, diagnostics and scratch for forbidden evidence.

## 4. Public callers and commands

- [x] 4.1 Expose StressComparison and dispatch leading compare. Test external classpath and named-module callers, exact command grammar, summary bytes, stderr and statuses 0, 1 and 2. Recheck existing AuditCallerTest, AuditCliTest, stress and source commands.
- [x] 4.2 Add runnable direct and reviewed Java and CLI examples to Audit documentation and extend example.py without changing A3 grants. Update README.md, ROADMAP.md and DEVELOPMENT.md. Run examples on JDK 25 and reconcile 5/6 and 3/5 occurrences, 4/5 and 3/5 keys and all five decisions against the files.

## 5. Integration verification

- [x] 5.1 On JDK 25 with compatible Simplicity installed run `mvn -pl lingua-bg-audit -am clean verify` and `mvn clean verify`. Run `mvn -f lingua-bg-core/pom.xml clean install`, `mvn -f lingua-bg-interchange/pom.xml clean install` and `mvn -f lingua-bg-audit/pom.xml clean verify`. Check Surefire counts and report empty phases and environmental failures separately.
- [x] 5.2 Repeat packaged examples, offline verification and Turtle smoke checks on both launch paths with refreshed dependencies. Verify `bg: 5` and run StressHeapCheck at 32 MiB for two lines of `25000/100000`. Review JPMS exports, Java targets, numeric metrics, stream ownership and unchanged dictionary and extraction contracts.
- [x] 5.3 Reconcile every scenario with verification evidence, review the diff and run `openspec validate compare-stressed-forms --strict`.
