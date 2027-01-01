# Tasks

## 1. Characterize existing Core behavior

- [x] 1.1 Read JAVA_STYLE.md and add `StressUtilsTest` before production edits. On JDK 25 with compatible Simplicity, run `mvn -f lingua-bg-core/pom.xml -Dtest=StressUtilsTest test`. Check null and empty input, precomposed and decomposed `ѝ`, raw counts on consonants and repeats, first UTF-16 index and returned letter.
- [x] 1.2 Record the observed utility behavior in Core test fixture notes. Check the notes against the assertions and confirm `core.util` remains unexported.

## 2. Add the public analysis

- [x] 2.1 Implement the Java 11 factory and immutable result in the existing Core export with Javadoc for inputs and coordinates. Run `mvn -f lingua-bg-core/pom.xml -Dtest=BulgarianStressTest test` with assertions for exact originals, null, empty input, whitespace, immutable lists and concurrent calls.
- [x] 2.2 Implement vowel numbering and NFC comparison. Extend and rerun the focused test for all vowel letters, case, both accents, multiple positions, `й`, standalone and embedded `ѝ`, and the A2 spelling examples in the spec.
- [x] 2.3 Preserve misplaced and extra marks and expose immutable diagnostics. Rerun the focused test with the spec's exact keys, reasons, NFD indices and positions for leading, consonant, repeated and mixed marks, including the supplementary character case.
- [x] 2.4 Add the opt-in lookup and sequential ID regression to Core tests. Run `mvn -f lingua-bg-core/pom.xml test` and check dictionary, grammar, known-defect and persistence results alongside both stress suites.
- [x] 2.5 Document the API in the Core README, link it from the root README and update ARCHITECTURE.md. Include a Java 11 example showing `въ́лна` and `вълна́` yielding `вълна` with positions `[1]` and `[2]`. Explain the standalone flag and why callers should inspect diagnostics before grouping.

## 3. Verify packaging and compatibility

- [x] 3.1 On JDK 25 with compatible Simplicity installed, run `mvn -f lingua-bg-core/pom.xml clean verify` and root `mvn clean verify`. Check Surefire counts and report empty phases and environment failures separately.
- [x] 3.2 Extend and run the DEVELOPMENT.md Core smoke checks. Compile the documented consumer with `javac --release 11` and verify the example, canonical variants, breve and malformed marks on the classpath and module path on Java 11, 17, 21 and 25. Check a named consumer needs no access overrides.
- [x] 3.3 Inspect the packaged JAR with `jar --describe-module` and `javap -verbose`. Confirm unchanged exports and requirements, major version 55 for the new API and no changes to legacy signatures, UID encoding, lemma order, serialization, stream ownership or CLI behavior in the diff.
- [x] 3.4 Match every scenario to test or smoke evidence, record results in verification.md and run `openspec validate add-bulgarian-stress-analysis --strict`. Review the documentation and delta against the delivered API before sync.
