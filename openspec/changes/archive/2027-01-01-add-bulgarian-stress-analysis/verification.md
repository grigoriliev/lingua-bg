# Bulgarian stress verification

## Scenario coverage

The [delta](specs/bulgarian-stress/spec.md) maps to the following Core
JUnit methods in BulgarianStressTest unless a different class is named.

| Scenario | Evidence |
| --- | --- |
| An unmarked spelling, empty input, missing input | `acceptsAnyNonNullSpelling` checks both lists, flag, strings and null rejection |
| Independent results | `independentImmutableResults` checks separate calls and mutation attempts |
| Uppercase vowels and non-vowels | `numbersOnlyBulgarianVowels` checks both cases and skips Й and Ь |
| Two patterns for one spelling | `keepsCaseAndAllPositions` and the packaged consumer check both вълна positions |
| Accent choice and case | `keepsCaseAndAllPositions` checks вода with acute and grave and uppercase ВОДА |
| Breve preserves a consonant | `numbersOnlyBulgarianVowels` and the consumer check both forms of майка́ |
| Multiple vowels carry marks | `keepsCaseAndAllPositions` checks positions 1 and 3 in планина |
| Distinguish the two lowercase spellings | `standaloneGraveIRequiresTheWholeSpelling` checks и and both representations of ѝ |
| Capitals and embedded grave | The same method checks Ѝ, И with grave, мѝр and surrounding spaces |
| Unattached accent and consonant accent | `retainsMisplacedMarksAlongsideValidStress` checks indices 0 and 2 and a valid position |
| Extra accents on one vowel | `retainsEveryExtraAccent` checks the key and both repeated accents at indices 2 and 3 |
| A decomposed consonant follows a supplementary character | `diagnosticsUseDecomposedCodePoints` checks index 3 and diagnostic equality across canonical variants |
| Comparison spelling remains opt-in | `DictionaryTest.stressComparisonIsOptInAndConsumesNoEntryIds` checks both lookup keys and the next ID |

`spacingAndEnclosingMarksStayWithTheirBase` also checks mixed diagnostics
across Mc and Me marks. Before production edits, all three StressUtilsTest
cases passed. The [fixture notes](../../../../lingua-bg-core/src/test/resources/README.md)
record that legacy behavior. Focused BulgarianStressTest runs passed with
2, 5 and finally 9 cases.

## Packaged Core

Compiled the [development consumer](../../../../DEVELOPMENT.md#smoke-checks)
on JDK 25 with `javac --release 11`. All eight assertion-enabled launches
passed on the classpath and as module smoke without access overrides.
The runtimes were Corretto 11.0.33.1, Corretto 17.0.21.1, Debian OpenJDK
21.0.13.1 and Corretto 25.0.5.1. The existing duplicate-word diagnostic
appeared as expected. The [README example](../../../../lingua-bg-core/README.md#bulgarian-stress)
also matched the two documented output lines byte for byte on all four
runtimes.

`jar --describe-module` showed only eu.ideya.lingua.bg.core exported,
eu.ideya.simplicity required and java.base mandated. The utility package
remains unexported. `javap -verbose` showed major version 55 for BulgarianStress,
MalformedMark and Reason. The public signatures match the design. Review
against 25d369a found only BulgarianStress.java added to production, leaving
legacy signatures, UID encoding, lemma order, serialization, stream ownership,
dependencies and CLI behavior unchanged.

## Maven and OpenSpec

Maven 3.9.9 on JDK 25 with the installed Simplicity snapshot matching
the sibling build (fd80aa5) passed `mvn -f lingua-bg-core/pom.xml test`,
`mvn -f lingua-bg-core/pom.xml clean verify` and root `mvn clean verify`.

| Suite | Tests |
| --- | ---: |
| Core (standalone and reactor) | 46 |
| Interchange | 254 |
| Audit, including Java callers and CLI on both launch paths | 79 |

All 379 reactor tests passed with no failures, errors, skips or empty
module test phases. Core included 6 dictionary, 9 grammar, 4 grammar
resource, 4 known-defect, 11 persistence and 12 stress tests. Passing
known-defect tests reproduce the existing limitations.

The default Java was 21. Used JetBrains Java 25 for focused tests and
checksum-verified temporary Corretto JDKs for missing runtimes and full
JDK tools. Sandbox DNS initially blocked the download check. Approved
network access resolved it. No build or runtime checks remain blocked.

Strict validation passed for the change and all 20 OpenSpec items.
