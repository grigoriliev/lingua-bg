# Proposal

## Why

Developers currently install Core before verifying Audit in a separate Maven invocation. Forgetting this step can leave Audit using an older snapshot even though the checkout contains matching Core coordinates.

## What Changes

- Add a root Maven reactor for full and selective builds without introducing parent inheritance.
- Explicitly disable deployment of the aggregator while preserving local installation and both modules' publication settings.
- Document when standalone commands still require an installed Core.

## Capabilities

### New Capabilities

- `maven-reactor-build` covers repository builds, standalone compatibility and deployment scope.

### Modified Capabilities

## Impact

Developers and build automation gain a root pom.xml. Update README.md, DEVELOPMENT.md, ARCHITECTURE.md and openspec/config.yaml. Keep both module POMs, Java targets, dependencies and runtime contracts unchanged. Simplicity remains external. No breaking changes or unresolved compatibility decisions are expected. Remote publication is outside scope.
