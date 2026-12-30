# Proposal

## Why

Linguistic resources can contain nested annotations, ordered alternatives and missing values that do not fit a flat table. Interchange can already traverse a compressed source and stream records through a writer session. JSON and JSON Lines support would let callers use that pipeline without flattening those values or collecting a whole corpus.

## What Changes

- Add `json` and `jsonl` readers, iterable writers and session writers for a shared immutable Java value type. Preserve exact number spellings, decoded strings, object member order, arrays and explicit nulls.
- Treat a JSON document as one record by default. Offer an explicit Java mode for streaming each element of a top-level array. Read JSON Lines one value per line.
- Specify strict UTF-8, duplicate-name rejection, record limits, content-free diagnostics and output finalization on success or failure.
- **BREAKING** Expand the packaged `formats` listing from three entries to five and update help. Include a direct JSON parser dependency in the runtime path.

## Capabilities

### New Capabilities

- `json-interchange` defines JSON values, document and sequence boundaries, bounded processing and pipeline behavior.

### Modified Capabilities

- `resource-interchange` adds typed keys to the combined built-in registry and updates Java and CLI discovery while preserving the original text-only factories.

## Impact

At `9232e2d`, [LinguaBGInterchange](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/LinguaBGInterchange.java) uses [TextFormats.registry()](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/TextFormats.java) and the CLI tests expect exactly three entries. A separate combined factory keeps callers relying on that Java registry stable. Scripts comparing exact output and manually assembled runtime paths need updating.

Use the existing Java 21 Interchange module, its sole exported package and the existing [record session](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordSession.java). Keep parser types internal. Core, Audit, traversal and existing codecs retain their contracts.

This change covers generic serialization and discovery. It excludes JSON-LD interpretation, source-specific fields, schema inference, automatic table mapping, provenance reports, resource profiles and new CLI commands. Use synthetic fixtures only.
