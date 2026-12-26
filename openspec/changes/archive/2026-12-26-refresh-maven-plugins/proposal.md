## Why

Core and Audit use different compiler and documentation plugins. Developers can use current stable releases while retaining the Java targets established in 0f13c99.

## What Changes

Align the explicitly configured Maven plugins. Keep local snapshots, current stable JUnit and Commons CLI, and Java 17 compatible Jena.

## Capabilities

### Modified Capabilities

- `maven-reactor-build` aligns shared plugin versions for independent builds.

## Impact

Only build tooling changes. No breaking API, runtime or data changes are expected.
