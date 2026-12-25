## Context

The projects have independent POMs. Core requires Simplicity through JPMS. Audit resolves Simplicity through Core and also requires Jena. See proposal.md for the current target mismatch.

## Goals / Non-Goals

Make Java compatibility verifiable at compilation and at runtime. Keep existing compiler plugins and dependency versions. Leave exports, ID and lemma ordering, serialization, stream ownership, concurrency and CLI behavior untouched.

## Decisions

- Replace maven.compiler.source and maven.compiler.target with maven.compiler.release set to 11 in Core and 17 in Audit. Unlike source and target alone, release checks available platform APIs. Keeping Audit at 16 offers no runtime benefit with Jena 5.6.0.
- Set maven.compiler.testRelease to 17 in each POM, matching the sibling Simplicity pattern. A shared production and test release would constrain Core tests to Java 11.
- Select JDK 17 through JAVA_HOME and verify Maven's runtime before building. Release properties alone cannot select the JVM. Avoid adding toolchain configuration or rejecting newer JDKs. Use Java 11 separately for the packaged Core consumer check.

## Risks / Trade-offs

- A Simplicity snapshot may use newer bytecode. Run the Java 11 smoke check against the actual resolved artifact.
- Empty test phases can hide a misconfigured test release. Compile and execute temporary test probes in an isolated copy and inspect the resulting classes.
- Audit clients on Java 16 lose class loading compatibility. Document the upgrade before distribution.

## Migration Plan

Install compatible Simplicity, rebuild and install Core, then verify Audit. Update developer guidance alongside the POMs. To roll back, restore the previous settings and documentation and repeat the clean builds in dependency order. No data migration is needed.
