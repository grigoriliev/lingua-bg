# Design

## Context

`85a5536` introduced the registry and local Jena loader. `22290ad` moved the build to Java 25 while leaving Audit on Jena 6.4.0. The independent Audit POM has no test dependency. Only `eu.ideya.lingua.bg.audit` is exported. The registry implementation and RDF classes are private to the module.

## Goals / Non-Goals

Give later changes a repeatable comparison against the current Java and command surfaces. Keep incidental library logging, stack frame text and implementation package access outside the compatibility criteria. Leave loader resource management, default registration, dictionary behavior and Interchange untouched.

## Decisions

1. **Run during test.** Match Core's test-scoped JUnit Jupiter 6.1.3 and Surefire 3.7.0 with `failIfNoTests`. Use the current production classes directory and Maven-resolved runtime dependencies during test. The JAR does not yet exist on a clean build. Repeat smoke checks against the packaged JAR at verification. A separate integration-only suite would leave `mvn test` uncovered.
2. **Exercise real consumers.** Compile a small caller from a test fixture with the active JDK, both as an ordinary class and as a separate module requiring Audit. Use only exported contracts, including the category constants, ID and result constructors, registry defaults and application constants. Inspect exports without access overrides. Test the built-in registration via the default command. A same-module test alone could miss a broken export.
3. **Isolate process state.** Launch fresh JVMs for the CLI because it calls `System.exit` and uses process streams and a working-directory base. Supply only production runtime entries, excluding dependency POMs and test libraries. Follow DEVELOPMENT.md for `--add-modules ALL-MODULE-PATH`. Use independent temporary directories, UTF-8 fixtures, separate captured streams, bounded waits and cleanup after child termination. Avoid global stream replacement and concurrent reuse of paths.
4. **Compare observable results.** Check exact successful stdout including blank lines after accounting for platform line endings. Check application diagnostics and status separately. Malformed input can add timestamped parser output. Check for absence of a report and the expected failure category without freezing third-party logging. Use the existing three requirements as well as the new cases.

## Risks / Trade-offs

- Parser differences → JDK 25 probes of the packaged CLI gave five labels on both paths and the unknown selection printed `Optional.empty`. Isolated module-path probes gave `bg: 2` and `en-US: 1` for the case fixture and one label for the relative/absolute pair. Generate the absolute IRI from the child working directory and place input below it. Recheck both paths before accepting the baseline.
- Cost of subprocesses → keep fixtures small and reuse compiled clients. A failed launch must fail the test, even when a nonzero command exit is expected.
- Reactor dependency drift → retain Maven's selected Core and transitive Simplicity. Avoid a hardcoded local snapshot or a new dependency on Interchange. Preserve Java 11 Core production classes and Java 25 Audit and tests.

## Migration Plan

Land the tests and build checks together. Document observed quirks separately from supported input formats. A rollback removes only the test setup, fixtures and related documentation. Any intentional CLI or API change needs its own reviewed delta.
