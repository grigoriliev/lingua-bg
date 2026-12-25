# Proposal

## Why

On Java 11 and 17 the packaged Core module fails to initialize noun labels during BTB conversion. Simplicity cannot load Core's encapsulated ErrorsBundle. Simplicity commit 4aa248c now lets Core supply its own resolver.

## What Changes

Use the new constructor in Core I18n and document reproducible classpath and module-path checks.

## Capabilities

### New Capabilities

### Modified Capabilities

- `java-compatibility` gains packaged bundle initialization and locale reload scenarios.

## Impact

Core consumers must refresh the Simplicity snapshot at build time and runtime. Core exports, public signatures, dictionary formats and Audit behavior stay unchanged.
