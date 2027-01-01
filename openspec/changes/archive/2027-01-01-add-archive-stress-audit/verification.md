# Archive stress audit verification

## Scenario evidence

| Scenarios | Checks |
| --- | --- |
| Mixed marks, standalone grave i, form boundaries and other tokens | StressCountsTest checks all four grave i variants, embedded grave, mixed valid and malformed accents, overlapping multiple, decomposed й, attached marks, Unicode whitespace, punctuation, mixed scripts and hyphen placement. |
| Roadmap fixtures and exact totals | AuditCallerTest compiles caller/Caller.java on both paths. It checks full summaries for plain and ZIP A and B and the combined review. StressCountsTest checks the unreduced 2/4 pair. |
| Empty denominator and record failures | StressInputTest checks empty text, header only, missing and malformed headers, malformed entries, invalid UTF-8 in a later leaf and the 8 MiB line limit. StressCountsTest covers exclusions only. |
| Nested duplicates and dictionary payloads | StressInputTest selects data.tar then bg.dic at TAR positions 1 and 3. It checks separate headers, blanks, escaped slash, phrases, morphology, a skipped invalid companion and compression without another selector. StressInput uses one visit per input and one typed read per callback. |
| Incomplete selection, unreadable file and failure after a leaf | StressInputTest checks missing and wrong-case selectors, omitted levels, missing and nonregular inputs, a skipped entry beyond limits and a corrupt final ZIP CRC. Exceptions expose only a bounded code. |
| Large independent runs | StressHeapCheck under JDK 25 with `-Xmx32m` produced `25000/100000` twice, plain and ZIP, with over 32 MiB of distinct forms each. StressInputTest checks concurrent successes and a failure. |
| Later refusal, unsupported projections and independent reader settings | ReviewedStressTest checks wrong fields, formats, language, pins, review status, operations and BOM and byte limits. The positive review denies trace, retention, comparison and export. ReviewBindingsTest and VerificationTest cover unchanged inventory policy. |
| Relocation and drift | ReviewedStressTest checks exact totals under another root, no extra files, unrelated data, replay after a change outside the selected leaf, all digests before decoding and final digest mismatch with the original timestamp and size restored. |
| Explicit command, bad arguments and safe failure | StressCommandTest checks both launch paths, raw UTF-8 output and LF, repeated members, JSON null, refusal, invalid collection, missing match, late record error and statuses 0, 1 and 2. |
| Existing invocations | AuditCliTest and SourceCommandTest exercise help, version, unknown selections, source verification and default Turtle output on both paths. |

An additional local check gave both form inputs permission for inventory,
denied transformation on the second and verified the collection. After
removing the first artifact, stress counting still returned only
`PERMISSION_DENIED` on stderr with status 1. A separate twelve-line input
with all text exclusions produced one multiple, one marked, one unmarked
and coverage 1/2.

## Environment

Maven 3.9.9 defaulted to Java 21. Selected JDK 25 explicitly. Installed
Simplicity fd80aa5 with 25 passing tests. Initial checks used JetBrains
25.0.5.1. Its runtime lacked the jar command, so descriptor inspection
and subsequent builds used Corretto 25.0.5.1.

An early reactor run compiled Audit before the updated caller's Format API
was present. Both caller launches failed compilation. An Audit-only test
filter then selected zero Core cases and Surefire stopped the run. The clean
selected reactor rerun passed with 46 Core, 254 Interchange and 87 Audit
tests at that stage. Later focused runs selected tests in each module.

## Build and compatibility checks

The full reactor passed 46 Core, 254 Interchange and 99 Audit tests.
Core covered 6 dictionary, 9 grammar, 4 grammar resource, 11 persistence,
4 known defect and 12 stress cases. Core and Interchange sources are
unchanged. The packaged Core consumer in DEVELOPMENT.md passed on Java
11, 17, 21 and 25 on both launch paths, including ordered lookup, labels,
stress and expected duplicate diagnostics.

A disposable reactor missing the Interchange README first failed because
its profile tests read that fixture. After restoring the documentation,
Core and Interchange passed and the selected reactor correctly failed in
Audit with `No tests to run!` when its test tree was absent.
After installing matching snapshots, changing the expected other count
from 10 to 11 in the disposable StressCountsTest correctly failed standalone
Audit verification with one assertion failure in three cases.

Both `mvn clean verify` and `mvn -pl lingua-bg-audit -am clean verify`
passed with the same totals. Standalone clean installs of Core (46) and
Interchange (254), followed by standalone Audit clean verify (99), passed.
All five final builds had zero failures, errors, skipped tests or empty
module test phases. The aggregator packages a POM only.

## Packaged checks

The regenerated Maven path matched runtime-path.txt after retaining JARs
only (the general classpath also listed the Jena POM). One Log4j SLF4J
provider was present. Each module exported only its namesake package.
Audit required Core and Interchange privately. All production class files
including descriptors were major 55 for Core and 69 for Interchange and
Audit. Test classes were 69. The Audit JAR contained the production schemas
and declarations and excluded test classes and fixtures.

On JDK 25 the packaged external caller passed with assertions enabled on
both paths. The named caller required only Audit. The README Java example
printed 5/6, 3/5 and 8/11. Direct and reviewed CLI JSON matched byte for
byte on both paths. Default Turtle printed only rdf.labels and bg: 5.
Offline verification produced distinct attempts, matching software hashes,
both documented configuration hashes and the documented inventory digest.
Report corruption failed with OUTPUT_IO and input drift with DIGEST_MISMATCH.

Reviewed the source, docs and scenario deltas. No changes to Core UID
encoding, lexeme ordering, serialization or stream ownership. The source
and Turtle paths retain their existing behavior. `git diff --check`,
`openspec validate add-archive-stress-audit --strict`,
`openspec validate --all --strict` (21 items) and `openspec doctor` passed.
