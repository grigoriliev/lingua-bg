# Proposal

## Why

Interchange readers deliver records to a callback, while writers pull records from an iterable. An application converting a large TSV archive to CSV needs a way to write each row as it arrives, keep one output sequence across members and report a late failure without finalizing an incomplete result.

## What Changes

- Add a synchronous Java pipeline for direct transfer and typed transformations. A transformation can skip an input, map it to one output or emit several outputs in order.
- Expose an opt-in streaming writer with a per-output session. Distinguish successful completion from cleanup after failure, including when a container fails after delivering its last record.
- Make the built-in text, CSV and TSV writers available through both the existing iterable API and the new session API. Add a typed registry lookup for streaming support.
- Demonstrate a single-stream transfer and a multi-member traversal using synthetic Bulgarian fixtures.

## Capabilities

### New Capabilities

- `streaming-record-pipeline` covers direct transfer, transform composition, session lifetime, incremental delivery and failure propagation.

### Modified Capabilities

- `resource-interchange` adds optional streaming writer discovery alongside existing writer registration and lookup.
- `text-and-delimited-formats` extends the built-in writers with session output, preserving byte encoding, record limits and diagnostic numbering.

## Impact

At `507553f`, [ResourceReader](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceReader.java) and [ResourceWriter](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceWriter.java) support independent single-pass operations. [TextFormats](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/TextFormats.java) supplies all three format pairs. Existing Java clients keep their reader and writer lambdas, custom registries, format descriptors and stream ownership. A custom writer must opt in to support sessions. No breaking change is intended.

Keep the Java 21 target, dependency graph, JPMS exports, CLI commands and output unchanged. This proposal covers the library API only. Defer a conversion command, automatic schema mapping, provenance reports, JSONL and linguistic normalization. Parallel execution, retry, rollback and atomic file replacement are outside scope.
