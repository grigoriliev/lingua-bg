## 1. Configure the separate Maven builds

- [x] 1.1 Confirm java, javac and mvn -version report JDK 17, locate a Java 11 runtime for Core and install the compatible Simplicity snapshot.
- [x] 1.2 Replace source/target in both POMs. Check effective Maven properties for release/testRelease of 11/17 in Core and 17/17 in Audit.
- [x] 1.3 Run mvn -f lingua-bg-core/pom.xml clean install followed by mvn -f lingua-bg-audit/pom.xml clean verify on JDK 17. Record empty test phases separately from failures.

## 2. Verify compatibility

- [x] 2.1 Inspect packaged classes including module descriptors for major versions 55 in Core and 61 in Audit. Compare exports and public signatures with the baseline.
- [x] 2.2 In an isolated copy confirm a Core production call to Stream.toList() fails compilation for the missing API. Remove the probe before further checks.
- [x] 2.3 In each isolated project compile a temporary record under src/test/java via Maven, run its assertion on Java 17 and verify major version 61 and absence from the production JAR.
- [x] 2.4 Run the documented dictionary smoke check against packaged Core and Simplicity on Java 11 and 17. Confirm lemma resolution and ordering.
- [x] 2.5 Run the documented Audit smoke checks on Java 17 and verify an empty Turtle input emits only the rdf.labels heading on stdout.

## 3. Align guidance

- [x] 3.1 Update README.md, DEVELOPMENT.md and openspec/config.yaml. Check all three against the verified JDK, release and runtime matrix and document how to repeat the checks.
- [x] 3.2 Review the diff for unintended dependency, API, data or CLI changes and run openspec validate standardize-java-build-targets --strict.
