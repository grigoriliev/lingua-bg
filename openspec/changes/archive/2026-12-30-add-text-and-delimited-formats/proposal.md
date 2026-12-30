# Proposal

## Why

Interchange can already locate a compressed word list or a table inside an archive. Applications still have to supply every record reader and writer, so they can disagree about empty fields, quoted text and Bulgarian spelling before any linguistic analysis begins.

## What Changes

- Supply Java readers and writers for UTF-8 lines (`text`), comma-separated rows (`csv`) and literal tab-separated rows (`tsv`). Keep leading and trailing spaces, empty fields, repeated records and original Unicode sequences.
- Expose typed format keys and a built-in registry for Java callers. Preserve the empty builder for custom registries.
- Specify record boundaries, CSV quoting, explicit byte order mark handling, per-record limits and failure locations. Exercise the same handlers on standalone streams and selected archive members.
- **BREAKING** The packaged `formats` command will print three entries instead of zero bytes. Help will reflect the available formats.

## Capabilities

### New Capabilities

- `text-and-delimited-formats` defines the record types, UTF-8 handling, supported dialects, output conventions and incremental failure behavior.

### Modified Capabilities

- `resource-interchange` defines Java access to the built-ins and updates the packaged discovery contract.

## Impact

At `2c1ef97`, [LinguaBGInterchange](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/LinguaBGInterchange.java) builds an empty registry. [ResourceSource](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceSource.java) already delivers borrowed payload streams. The new handlers use the existing reader and writer signatures and the single exported package. No new runtime dependency, Java target change, container behavior change or Core or Audit migration is proposed.

The dialects are intentionally narrow. Headers and comments remain ordinary records. Defer column mapping, alternate encodings, source profiles, conversion commands, writer sessions, JSONL and linguistic interpretation. Use synthetic fixtures only. No compatibility claim is made for a particular resource release.
