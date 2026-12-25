# Proposal

## Why

Core targets Java 11, but its source and target settings allow accidental use of newer platform APIs. Audit emits Java 16 classes even though Jena 5.6.0 already requires Java 17.

## What Changes

- Use JDK 17 for development and test execution in both Maven projects. Follow Simplicity's separate production and test release settings.
- Compile Core for Java 11 and both modules' tests for Java 17. Verify the packaged Core library with Simplicity on an actual Java 11 runtime.
- **BREAKING** Raise Audit class files from Java 16 to 17. Consumers loading individual Audit classes on Java 16 must upgrade.
- Document the runtime requirements and repeatable compatibility checks.

## Capabilities

### New Capabilities

- `java-compatibility` covers production JARs, supported runtimes and test compilation for both projects.

### Modified Capabilities

## Impact

Update both POMs, README.md, DEVELOPMENT.md and the outdated target guidance in openspec/config.yaml during implementation. Keep Jena 5.6.0, existing dependencies and the separate builds. No changes to public signatures, module exports, dictionary formats, lookup semantics or CLI output are intended. No new test framework or publishing step is proposed.
