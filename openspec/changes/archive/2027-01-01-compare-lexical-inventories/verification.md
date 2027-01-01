# Verification — compare-lexical-inventories

## Scenario evidence

| Delta | Evidence |
| --- | --- |
| Reviewed admission | InventoryBindingsTest exercises independent grants, annotation fields, denied retention or tracing, symlinks, pins and source identity. InventoryTest checks later denial with the earlier artifact missing. The example generator leaves all record permissions disabled. |
| Comparable selections | InventoryReaderTest visits both copies of a nested dictionary, counts both headers and ignores accented morphology. It also checks a selected column in a wider TSV and independent XML arrays. InventoryTest checks strict multi-target width and MISSING_ROLE with null metrics. |
| Inventories and pair metrics | InventoryKeysTest enumerates exact and normalized keys and the five exclusions. InventoryTest checks unmarked duplicates, the ZIP pair (2/8 and 4/6), empty unions, 0/1, reversed exclusive counts and single-input results. |
| Family coverage | InventoryTest checks mirror credits and notices, additions 1, 0, 1, 0 in original order and 2, 0, 0, 0 after reordering, family similarity 1/2 and identical unresolved sources. |
| Diagnostics and examples | InventoryKeysTest checks all five categories, both cases of all six script substitutions, isolation, reordered records and ordered supports. InventoryCommandTest checks exact output with and without originals. |
| Complete execution | InventoryReaderTest corrupts an archive after traversal while restoring the timestamp, misses a selector and fails late in XML. InventoryTest checks wrapped callback limits, independent concurrent attempts, borrowed stream ownership, immutable results, output length including LF and safe failures. |
| Capacity | A repeated one-letter word fits 14 aggregate memberships and 28 UTF-8 bytes with unknown family. Lowering either ceiling by one fails. With 32 empty selections and 32 known families, 1,984 rows fit and 1,983 fails. InventoryTest also exercises signed long overflow. |
| Public contracts | InventoryCommandTest checks both launch paths, usage, late failure and exit codes. AuditCallerTest compiles and runs the external caller on each path. The module README includes the command, Java client and refusal case. |

## Compatibility review

Changes are confined to Audit, examples, documentation and this change.
The existing exported package contains the new API. ReviewBindings shares
pin and identity checks while preserving single-role admission for existing
commands. StressCounts uses the shared candidate classifier. Comparison
keeps trimmed spellings and its malformed-review path. InventoryReader uses
the existing artifact measurements, stability and final digest checks.
WordInput and SUMMARY projections own traversal and close private sinks.
No evidence files or dictionary entries are created by inventory. Core UIDs,
lemma order, serialized indexes and Interchange readers and formats are
unchanged. No POM or module descriptor changes.

## Environment and retries

Used JetBrains JDK 25.0.5.1 and Maven 3.9.9. The default JVM was 21.
The first Simplicity install could not copy test resources in the read-only
sibling directory. The authorized retry at fd80aa5 installed the snapshot
after 25 passing tests. A first reactor attempt compiled the new admission
tests before their implementation was in place. The clean retry passed
46 Core, 254 Interchange and 174 Audit tests during implementation.

A focused inventory-only reactor filter selected zero tests in Core and
Surefire stopped the run. The corrected focused run included PersistenceTest
and ProfileProjectionTest in the prerequisite modules.

The JetBrains distribution lacks jar and javap. Used the installed JDK 27
tools only for descriptor and signature inspection. Class-file headers show
major 55 for all Core production classes and 69 for Audit, Interchange and
all three test trees. Each module still exports only its namesake package.
The new signatures contain only Audit and JDK types.

## Regression comparison

Compiled the prior StressCounts, Comparison, ReviewBindings and LinguaBGAudit
from aaaa609 on JDK 25 in a separate directory against the same dependencies.
Compared stdout from stress and profile and both summary and JSON Lines
findings bytes for A and B on the reviewed ZIP and projected pairs. All six
runs matched the current implementation byte for byte.

## Maven results on JDK 25

| Command | Core | Interchange | Audit |
| --- | ---: | ---: | ---: |
| `mvn clean verify` | 46 | 254 | 191 |
| `mvn install` | 46 | 254 | 191 |
| `mvn -f lingua-bg-core/pom.xml clean install` | 46 | — | — |
| `mvn -f lingua-bg-interchange/pom.xml clean install` | — | 254 | — |
| `mvn -f lingua-bg-audit/pom.xml clean verify` | — | — | 191 |

All five commands passed with zero failures, errors or skips. Dashes denote
modules outside the command. No module test phase was empty in these runs.
The root aggregator is POM-only. Standalone Audit regenerated runtime-path.txt
with the installed Core and Interchange snapshots.

## Packaged checks

On JDK 25 compiled the documented clients for classpath and named module
use. Repeated the CLI checks with the standalone Audit JAR and regenerated
runtime path. Both launch paths produced identical aggregate bytes and
identical example bytes. Java and CLI agreed on EXACT 2/8 and CORE 4/6 for
the ZIP pair. The example response had two stress groups. Both modes refused
the forms-only reviews with exit 1, empty stdout and PERMISSION_DENIED.

- Offline verification returned VERIFIED with the published inventory hash,
  both configuration vectors, matching runtime JAR digests, one Log4j SLF4J
  provider and distinct attempt IDs. Changing the data gave DIGEST_MISMATCH.
  Changing the report caused the Java recheck to return OUTPUT_IO.
- Stress fractions were 5/6, 3/5 and 8/11. Projected coverage was 3/4.
  Feature rows had one spelling and the XML entry had two forms.
- Direct and reviewed comparison summaries matched in both directions.
  Checked four and three JSON Lines decisions, both mountain links, missing
  spellings планина́ and река́, receipts, comparison refusal and XML subrecords
  1 and 2. Turtle printed only the rdf.labels heading, blank line and `bg: 5`.
- At 32 MiB each, StressHeapCheck printed 25000/100000 twice, ProjectionHeapCheck
  printed 10000/40000 and 50000/80000, FeatureHeapCheck printed `tsv 40000 2`
  and `xml 80000 3`, and InventoryHeapCheck printed `40000 2`.

Reviewed the changes against the delta. `git diff --check` and
`openspec validate compare-lexical-inventories --strict` passed.
