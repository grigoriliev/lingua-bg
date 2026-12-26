## Context

The modules have independent release settings. Only Audit requires Jena ARQ and Core.

## Goals / Non-Goals

Adopt Java 21 for development and Audit while keeping Core runnable on Java 11. Preserve JPMS exports, CLI semantics and persistence.

## Decisions

Set both test releases and Audit production to 21. Keep Core production at 11. Use one Jena 6.4.0 dependency graph. A Java 17 profile would require a second Jena line and a separate test matrix.

## Risks / Trade-offs

Audit no longer loads on Java 17. Verify the packaged CLI and dependency resolution on Java 21 and test Core separately on Java 11 to catch runtime incompatibilities.
