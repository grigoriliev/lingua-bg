## Context

The aggregator is not a parent. Maven Central lists newer stable plugins.

## Goals / Non-Goals

Refresh build tools without changing runtime dependencies or module boundaries.

## Decisions

Pin Compiler 3.16.0, Enforcer 3.7.0, Javadoc 3.12.0 and Site 3.22.0 locally in both POMs to preserve standalone builds. Keep Surefire 3.7.0 in Core. Exclude milestones and betas. Jena 6.4.0 would require moving Audit to Java 21.

## Risks / Trade-offs

Duplicate pins can drift. Compare effective versions and verify class files and packaged consumers after the compiler upgrade.
