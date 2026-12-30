# Verification of add-conllu-support

## JDK 21 results

The baseline at `e05251b` ran 174 Interchange tests. The default runtime
could run cached classes but lacked the full compiler installation. All
compilation and clean builds used the complete OpenJDK 21.0.13.1 installation
with Maven 3.9.9. The compatible Simplicity snapshot was installed.

| Check | Result |
| --- | --- |
| `mvn -f lingua-bg-interchange/pom.xml clean verify` | 194 passed |
| `mvn -pl lingua-bg-interchange -am clean verify` | 194 passed |
| `mvn clean verify` | 33 Core and 194 Interchange passed, no skips. Audit had no tests. |
| Core clean install followed by standalone Audit clean verify | Passed. Audit had no tests. |
| Core dictionary consumer from DEVELOPMENT.md | Passed on Java 11 and 21 on classpath and module path, including expected duplicate diagnostics |
| Audit TTL smoke checks | Both launches gave untagged 1, bg 2 and en 1. Empty input gave just the heading and blank line. The freedict check exited 3. |
| Class files and public contracts | Core major 55, Audit and Interchange major 65, all compiled tests major 65. Identical javap public output for 94 existing Interchange classes. No module descriptor or dependency changes. |
| Packaged CLI with full runtime dependencies | Classpath and module path matched on help, formats, XZ inspect and list, extract data, settings, configuration digest and totals. Successful commands had empty stderr. |
| Developer guide and design | Sentences.java matched the 67-byte LF fixture. Bulgarian profile output matched all 199 bytes, with one payload, one decoded, completed and accepted sentence, zero filters and no sentence content in the report. |
| ConlluHeapCheck | 40000 sentences on a 32 MiB heap, matching counts and output digest |
| OpenSpec | Strict change validation passed. Strict all validation passed for 14 items. Doctor found the project root. |

## Scenario coverage

Each row groups scenarios in the corresponding delta, in specification order.

| CoNLL-U interchange | Evidence |
| --- | --- |
| Preserve metadata and annotations, placeholder fidelity | ConlluSentenceTest, ConlluCodecTest and ConlluProfileTest.mixedRows |
| Early delivery, no synthetic records, invalid framing, encoding and marker handling | ConlluCodecTest.deliversAtSeparatorAndEof, rejectsMalformedSentencesWithoutDelivery and chargesInternalCrLfAndStopsBeforeEnd |
| Incomplete annotation, malformed layout, relative order, invalid sequence and row-specific constraints | ConlluSentenceTest.rangesAndForwardReferences and invalidStructure, ConlluCodecTest.rejectsMalformedSentencesWithoutDelivery |
| Exact budget, local input and session output | ConlluCodecTest byte and line boundary checks, ConlluExtractionTest.sentencePositionsAcrossVisits |
| Equivalent output, invalid output and interrupted operation | ConlluCodecTest.identicalStreamingAndSinglePassOutput, noPartialInvalidSentence and propagatesFailuresAndReusesHandlers |

| Extraction provenance | Evidence |
| --- | --- |
| Effective options only, existing reports | ConlluExtractionTest.effectiveOptions and unchangedDefaultCopyConfigurations compare compact settings and the five baseline default copy digests |
| Multiple payloads | ConlluProfileTest.simultaneousArchiveRuns and ReportCheck reconcile local inputs 1, 2, 1 with outputs 1, 2, 3 |
| Read and mapping failures, write failure after projection | ConlluExtractionTest.sentencePositionsAcrossVisits, ConlluProfileTest.unresolvedOrExpanded and ProfileCommandTest.archivedSentences |

| Resource interchange | Evidence |
| --- | --- |
| Java lookup, registry scope, custom registry isolation | BuiltInFormatsTest and separate named client resolving all six typed keys and rejecting TSV as String |
| Help, empty installation, packaged formats, listing registered capabilities, invalid invocation | CommandRunnerTest, CommandProcessTest and packaged launches |
| Existing writer lambda, session-capable writer, missing support, discovery compatibility | ResourceRegistryTest.streamingLookupSharesWriterSlotAndSnapshot, BuiltInFormatsTest and CommandRunnerTest |

The baseline CLI advertised csv, json, jsonl, text and tsv in that order,
each with read and write. The new listing prepends conllu with both directions.
The named Table, Transfer, Example and Combine clients also reproduced their
documented results.

| Resource profiles | Evidence |
| --- | --- |
| Nested selection, applicable options, sentence reader settings | ProfileRunTest.nestedSelectionAndSkippedLimits, ResourceProfileTest, ConlluProfileTest.readerAndProjectionIdentity and ProfileCommandTest.sentenceOptionsBeforeMissingInput |
| Preserve the sentence, select a specific row | ConlluProfileTest.mixedRows, ProfileCommandTest.plainSentences and the design example |
| Reject invalid or missing selections, extract archive members | ConlluProfileTest.readerAndProjectionIdentity, unresolvedOrExpanded and simultaneousArchiveRuns, ProfileCommandTest.archivedSentences |
