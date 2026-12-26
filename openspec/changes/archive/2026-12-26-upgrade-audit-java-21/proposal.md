## Why

Audit uses Jena 5.6.0 on Java 17. Jena 6.4.0 requires Java 21.

## What Changes

- **BREAKING** Build and run tests on JDK 21. Audit consumers need Java 21.
- Upgrade Audit to Jena 6.4.0 and preserve Core's Java 11 runtime baseline.

## Capabilities

### Modified Capabilities

- `java-compatibility` updates build, test and Audit runtime targets.
- `maven-reactor-build` updates reactor and standalone verification.

## Impact

Developers and Audit users must upgrade their JDK. Core consumers retain the same APIs and dependency set. CLI output and dictionary formats stay unchanged.
