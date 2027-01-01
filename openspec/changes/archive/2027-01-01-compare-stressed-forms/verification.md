# Comparison verification

## Word comparison

| Scenarios | Evidence |
| --- | --- |
| Mixed sources, role mismatch | ComparisonCommandTest combines direct ZIP text and reviewed lemmas, checks refusal without mapping and exact output with form=lemma. ComparisonInputsTest exercises independent settings and a restricted lemma grant. |
| Unsupported collection | ComparisonInputsTest checks unsupported profile format, language, mixed roles and extra projections before access. ReviewedStressTest covers the shared selector checks and reader settings. |
| Later refusal, restricted evidence | ComparisonInputsTest uses separate roots with the same input ID. It removes A before checking comparison, retention, tracing and source-position refusals on B. Aggregate and TSV still pass with positions forbidden. |
| Changed skipped bytes | ComparisonInputsTest changes a skipped ZIP entry's CRC and checks initial and final digest failures, including precedence over invalid text. It also checks relocation, repeated nested leaves and failed selection. |
| Equivalent accents and case, multiple and malformed accents | ComparisonTest checks acute and grave multiplicity, unmarked support, uppercase separation, standalone grave i and disjoint whole vectors. ComparisonWriterTest checks the multiple flag and the separate REPEATED review at NFD index 2. |
| Roadmap archives, additional variant, no marked origin | ComparisonTest checks all five counts in each direction and their sum. Adding въ́лна to B makes вълна covered from A and partial from B. Empty and unmarked origins produce five zeros. |
| One frequent word | ComparisonTest checks repeated links, link-free concurrent requests, overflow and boundaries for groups, patterns, marked candidates, text and positions. ComparisonBundleTest checks LIMIT through archive traversal and TSV encoding. |

## Audit findings

| Scenarios | Evidence |
| --- | --- |
| Aggregate success, usage error, private operational failure | ComparisonCommandTest checks raw stdout and stderr including LF, exact field order, identical summaries across modes, statuses 0, 1 and 2, and syntax errors before opening a missing collection. ComparisonBundleTest checks exceptions for bounded codes and absence of causes, suppressed details and stack frames. |
| Existing callers | AuditCallerTest compiles external clients on the classpath and module path, including the comparison API, receipt recheck, existing registry and mutable numeric metrics. AuditCliTest, StressCommandTest and SourceCommandTest cover legacy command behavior. |
| Duplicate support, positions include layout | ComparisonWriterTest checks repeated bytes, sorted spellings and patterns, empty counterpart, unmarked evidence and A records 5 and 6 for планина. Duplicate nested dictionaries yield TAR positions 1 and 3, record 3 and null subrecord. |
| Review without a valid match | ComparisonWriterTest checks ABSENT followed by the malformed B review and the exact encoded JSON record boundary excluding LF. |
| Missing in each direction, distinct variants | ComparisonWriterTest checks exact TSV rows for both directions, duplicate collapse, trimmed variants in Java string order and empty output against an unmarked target. |
| Repeated input identities | ComparisonBundleTest checks equal artifacts under distinct review and profile pins, original roles and mapping, policy versions, changed selection digests and altered or missing bundle files. |
| Output failure, late input failure | ComparisonBundleTest exercises competing runs, existing and symlink destinations, invalid UTF-8, corrupt skipped data, writer completion, write, close, readback and receipt failures. It checks cleanup, report privacy and failed rechecks. |

## Build environment

Maven 3.9.9 defaulted to Java 21. Selected Corretto 25.0.5.1 and used the
installed Simplicity snapshot. An initial Audit-only test filter selected no
Core tests and Surefire stopped. The sandbox denied a local Maven repository
write during Core installation. Retrying with permission installed both
matching snapshots. A TSV assertion initially reversed the Java string order
of въ́лна and вълна́. The corrected test passed. A selected reactor run saw
a JVM hsperfdata file lock warning on stdout in SourceCommandTest. Kept the
exact output assertions and isolated the verification builds in one process
namespace with separate build trees.

## Final results

Both `mvn clean verify` and `mvn -pl lingua-bg-audit -am clean verify`
passed 46 Core, 254 Interchange and 123 Audit tests. Standalone clean
installs of Core and Interchange and standalone Audit clean verification
passed the same module totals. No final module test phase was empty.
No tests failed, errored or were skipped. The aggregator packages only a POM.
The root build ran in the checkout. The final selected reactor and standalone
Audit runs used temporary copies with matching POMs and source trees.
Installed Core and Interchange classes matched the reactor byte for byte.

Each JAR exports only its namesake package. Audit requires Core and
Interchange privately. Production class versions are 55 for Core and 69 for
the other modules. All test classes are 69. No changes to Core dictionary
ordering, UID encoding, IDs, persistence, the numeric metric contract or
Interchange extraction formats. Audit owns file streams and final output
closure. Traversal lends payloads synchronously. The Java examples close
the streams borrowed by SourceCollection.load.

## Packaged runs

The README clients and commands passed on JDK 25 with the regenerated
classpath and module path. The final packaged rerun disabled JVM performance
data to avoid the host lock warning. Direct and reviewed summaries agreed
in both directions. A had 5/6 marked occurrences and 4/5 marked keys.
B had 3/5 for both. In decision order the counts were 1, 1, 1, 0, 1 from A
and 1, 0, 1, 0, 1 from B. The JSON Lines rows reconciled to those counts.
The missing lists contained only планина́ and река́ respectively.

A direct text ZIP paired with a reviewed dictionary ZIP gave the same
summary. Reusing an input ID preserved both report fingerprints. Revoking
positions blocked JSON Lines while TSV and aggregate succeeded. Revoking
comparison on B took precedence over missing A. The A3 fixture also refused
comparison. StressHeapCheck printed 25000/100000 twice at 32 MiB.

Offline verification reproduced the documented inventory and configuration
digests and the runtime JAR hashes. Report corruption yielded OUTPUT_IO and
input drift yielded DIGEST_MISMATCH. The stress example printed 5/6, 3/5
and 8/11. Only rdf.labels ran on the Turtle fixture and reported `bg: 5`.
