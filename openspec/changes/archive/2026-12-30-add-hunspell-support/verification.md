# Verification of add-hunspell-support

## Build and compatibility

The initial JDK 21 runtime ran 194 cached tests at `c7a937c` but lacked
`javac` and failed the first recompilation. All subsequent compilation and
clean builds used the full OpenJDK 21.0.13.1 installation and Maven 3.9.9
with the compatible Simplicity snapshot already installed.

| Check | Result |
| --- | --- |
| `mvn -f lingua-bg-interchange/pom.xml clean verify` | 216 passed, no skips |
| `mvn -pl lingua-bg-interchange -am clean verify` | 216 passed, no skips |
| `mvn clean verify` | 33 Core and 216 Interchange passed, no skips. Audit had no tests. |
| Core clean install followed by standalone Audit clean verify | Passed. Audit had no tests. |
| Core dictionary checks | Java 11 and 21 passed on both launch paths with expected duplicate diagnostics. Core tests include lookup, grammar and persistence. |
| Audit checks | Both launch paths produced untagged 1, bg 2 and en 1. Empty Turtle produced only the heading and blank line. The freedict invocation exited 3. |
| Compatibility | Identical `javap -public` output for all 103 prior Interchange classes and the module descriptor. No POM changes. Core major 55, Audit and Interchange major 65, all compiled tests major 65. |
| Heap | `HunspellHeapCheck` on 32 MiB processed over 39 MiB per role, verifying 40001 completed, one filtered, 40000 accepted and the incremental output SHA-256 for each. |
| OpenSpec | `openspec validate add-hunspell-support --strict` passed. `openspec validate --all --strict` passed for 15 items. Doctor found the project root. |

## Baseline and discovery

The baseline help described `conllu, csv, json, jsonl, text and tsv`. The
baseline listing used that order, one LF-terminated `read,write` line per ID.
Help and listing insert `hunspell-aff` and `hunspell-dic` after `csv`.
All prior descriptors and default copy configuration digests matched on
replay with resource ID `demo` and transform ID `copy`.

| ID | Record class | Configuration SHA-256 |
| --- | --- | --- |
| conllu | ConlluSentence | `963ad70f20b05c41117a8056517e8b6af4c6a1cd41a6b568a251634e91c683bb` |
| csv | DelimitedRow | `646607d728f0a6b0433c0549c1da5123d3c990a1ffa76c145624b28b2fa9f32c` |
| json | JsonValue | `ed686e390e4fbce78a25d7551ef567d0a172693712ed66a6a2b42bce8e0b7e6a` |
| jsonl | JsonValue | `95f9511672434d78c9e8760be984d25faedc71600505cad01ea58127c3f65107` |
| text | String | `1505eba7fff6a6422adac37f5a1ad048f91e5f0736c3e418352bc6e3a8badb7c` |
| tsv | DelimitedRow | `25ebdf80059f67399783a93565897b500dee4de13d1a1401aa2f9c718379712c` |

## Scenario evidence

| Scenario group | Evidence |
| --- | --- |
| Independent roles, streaming and isolation | HunspellProfileTest.separateArchiveRoles and repeatedNestedMembers, HunspellReaderTest.immediateIndependentReads |
| Approximate and invalid counts, literal slashes, phrases, annotations and incomplete entries | HunspellReaderTest.estimateOnly and literalWordsAndTails, HunspellRecordTest.decodedFieldsMustRoundTrip |
| Aliases, extensions, encoding declarations, continuation flags, class boundaries and truncation | HunspellReaderTest.directives and countedClasses, HunspellRecordTest.explicitKinds |
| Exact limits, safe diagnostics and caller failures | HunspellReaderTest.framingAndLimits, stopsAtFirstExcessByte and immediateIndependentReads, HunspellWriterTest.stopAtFirstFailure |
| Single-pass serialization, incomplete output and stable values | HunspellWriterTest.onePassAndImmediateOutput and validationBeforePublication, developer guide Words.java byte comparison |
| Typed and session lookups, registry scope, custom isolation and existing writer lambdas | BuiltInFormatsTest, ResourceRegistryTest and a separate named client resolving all eight keys and rejecting TSV as String |
| Help, packaged and custom listings, empty registry and invalid invocations | CommandRunnerTest, CommandProcessTest and packaged classpath and module-path comparisons with full runtime dependencies |
| Reader settings, nested selection and traversal limits | HunspellProfileTest.settings and repeatedNestedMembers, ResourceProfileTest, ConlluProfileTest and ProfileRunTest |
| Independent profiles, repeated members, layout and invalid paths | ProfileCommandTest.hunspellProfiles, HunspellProfileTest.filterBeforePathLookup, separateArchiveRoles, repeatedNestedMembers and failureStages |
| Lexical fields, heterogeneous directives and extensions | HunspellProfileTest.entryOrderAndEscapes and heterogeneousViews compare exact ordered JSON Lines |
| Configuration, projection, selection and role identity | HunspellExtractionTest.onlyEffectiveSettings, HunspellProfileTest.settings and separateArchiveRoles |
| Duplicate entries, counts, class comments and anonymous ranges | HunspellProfileTest.repeatedNestedMembers and heterogeneousViews with ReportCheck |
| Incomplete input, mapping, expanded output and finish failures | HunspellProfileTest.failureStages, HunspellExtractionTest.incompleteOutput and ProfileCommandTest.hunspellProfiles |

The named Table, Transfer, Example and Combine clients and the guide's Lines,
Project and Words examples matched their documented outputs. Packaged help,
formats, ZIP and XZ inspection and listing matched on both launch paths.
Sixteen successful packaged extractions covered both roles, plain and ZIP
input, both detail modes and both launch paths. Run IDs were distinct.
Data, settings, configuration digests and totals agreed across launch paths.
Invalid profiles exited 2 before creating destinations. Late syntax failures
exited 1 with a report and no published data.

The README commands reproduced the design examples on fresh destinations.
The dictionary produced 200 bytes from three completed lines, one filtered
and two accepted. The affix file produced 128 bytes from four completed
lines, one filtered and three accepted.
