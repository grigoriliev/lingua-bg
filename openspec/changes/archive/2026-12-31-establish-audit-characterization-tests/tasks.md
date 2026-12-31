# Tasks

## 1. Audit build and caller coverage

- [x] 1.1 Read JAVA_STYLE.md, select JDK 25, install compatible Simplicity and run `mvn -pl lingua-bg-audit -am clean verify`. Record the initial empty Audit phase separately from build failures.
- [x] 1.2 Add test-only Jupiter and configure Surefire in the Audit POM. Compile and run the caller fixture on both paths with `mvn -pl lingua-bg-audit -am test`. Check typed execution, metadata, category filtering, first exact ID, stream order, result map identity, application constants and the sole public export.
- [x] 1.3 Document the test command in DEVELOPMENT.md and update the test status in ARCHITECTURE.md and openspec/config.yaml. Confirm the command reports executed Audit cases.

## 2. CLI observations

- [x] 2.1 Build the isolated dual-launch harness with separate channels, timeouts and temporary working directories. Verify help, no arguments, version, missing input and invalid option outcomes, including exit status.
- [x] 2.2 Add the six-label roadmap file and synthetic graph cases. Check exact heading, blank line, sorted untagged/bg/en metrics, ignored comments, no total, empty input, repeated triples, distinct subjects, tag case and working-directory IRI resolution on both paths.
- [x] 2.3 Exercise default, explicit, mixed, repeated and unknown-only selections including a nonexistent path. Check `ttl`, `ttl/`, `ttl/x`, absent format and `freedict`, including stderr and statuses 0 and 3. Check status 1 and no report for missing files, bad syntax and nonliteral labels.
- [x] 2.4 Document fixture expectations and review instructions in Audit test resources. Compare DEVELOPMENT.md smoke examples with both runs and distinguish legacy quirks from proposed corrections.

## 3. Integration verification

- [x] 3.1 Run `mvn -pl lingua-bg-audit -am clean verify` and `mvn clean verify` on JDK 25. Record actual suite counts, skips, empty phases and environmental failures. Confirm matching reactor Core and unchanged Java targets.
- [x] 3.2 Run `mvn -f lingua-bg-core/pom.xml clean install` then `mvn -f lingua-bg-audit/pom.xml clean verify`. Repeat packaged classpath and module-path smoke checks from DEVELOPMENT.md with runtime dependencies. Compare `bg: 5` and the multilingual output, inspect JAR contents and verify unchanged public signatures and exports.
- [x] 3.3 In disposable copies verify zero discovered Audit tests fail the selected build and an intentionally failing Audit assertion fails standalone verification. Check failure reasons in Maven output.
- [x] 3.4 Review changes against both deltas and existing RDF scenarios. Record verification evidence and run `openspec validate establish-audit-characterization-tests --strict`.
