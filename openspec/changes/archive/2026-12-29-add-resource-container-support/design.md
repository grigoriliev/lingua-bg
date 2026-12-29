# Design

## Context

The [proposal](proposal.md) extends Interchange at the boundary immediately before a [ResourceReader](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceReader.java) receives bytes. The current [entry point](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/LinguaBGInterchange.java) supplies an empty record registry to a runner with injected output streams. Preserve that separation. See the [container scenarios](specs/resource-containers/spec.md) and [CLI delta](specs/resource-interchange/spec.md).

## Goals / Non-Goals

A Java caller can use the same reader for a standalone word list and a member inside several layers. A listing can identify a particular occurrence even when names repeat. A quick inspection identifies the outer chain only. Neither operation asserts that a linguistic record is valid.

Leave URLs, standard input, directories as sources, filesystem extraction, archive writing, character decoding of payloads and linguistic profiles outside this change. Preserve dictionary IDs, lemma order, morphology, serialization and all current record API signatures.

## Decisions

### Expose one local source and a scoped visitor

Add the following concepts to the existing exported package. Keep decoders, counters and dispatch internal. New public signatures should use JDK and Interchange types only.

| Proposed type | Responsibility |
| --- | --- |
| `ResourceSource` | Immutable local path with `inspect` and `visit` operations. Reopen for each operation. |
| `ContainerOptions` | Outer mode, finite limits and immutable exact selection path. No selector for inspection. |
| `ResourceLocation` | Root path and ordered steps. Each archive step carries the exact member name and its ordinal. |
| `ResourceVisitor` | Synchronous `accept(ResourceLocation, InputStream)` callback that may throw `IOException`. |

For example, the caller can adapt an existing reader with `source.visit(options, (where, bytes) -> reader.read(bytes, sink))`. The caller can retain the immutable location. A returned iterator of live streams would expose archive cursor movement to the consumer, so confine each borrowed view to its callback. Closing the view must leave the parent usable. Invalidate the view on return, drain through the underlying bounded layer on success and release wrappers from the inside out. Preserve the first failure and attach cleanup failures as suppressed exceptions.

Use a separate traversal context per operation, with one calling thread and no shared counters. Handlers retain their existing threading contract. No nested callback for a sibling can start until the current callback returns.

### Distinguish compression from archives

Use Apache Commons Compress and XZ for Java as direct, pinned Interchange dependencies. Check the locally available 1.28.0 and 1.12 respectively as candidates against Java 21, the resolved runtime graph and module descriptors before pinning. Include XZ on the resolved module path explicitly. Keep the module's sole export and avoid a dependency on Audit, Jena, Core or Simplicity. JDK ZIP and GZip alone would leave TAR, XZ and BZip2 uncovered.

Probe a bounded prefix at each boundary, replaying it once. Recognize gzip, bzip2, xz, ZIP local or empty-archive headers and TAR headers with valid checksums. Treat a short unmatched prefix as plain, including an empty file. Handle a standard empty TAR's two zero blocks explicitly and document the ambiguity with zero-filled data. Explicit plain bypasses all probes. Other explicit modes require a matching outer signature. Repeat detection on inner content. Never switch to plain after a recognized decoder fails.

Inspection follows only compression layers and stops at the first archive signature or payload. Listing and visitation traverse all entries including the unselected ones, so selection cannot hide a corrupt later member. Accept concatenated streams supported by the selected compression decoders and consume their trailers. Validate integrity where provided, including ZIP entry size and CRC, during full traversal. Never claim authentication of content.

### Keep archive boundaries explicit

Use sequential TAR access and stream compressor outputs. Validate effective names including long-name overrides before invoking a visitor. Reject control characters, absolute and drive paths, backslashes, empty names and any `..` path component. Preserve exact Unicode names without case folding, path normalization or deduplication. Never follow links. Count logical entries including directories in physical order, excluding format-internal extension headers. Reject unsupported special types and sparse entries. Apply selectors to the entire sequence of archive names, with no globbing or path splitting.

For ZIP, use seekable access to the original local file and enumerate central-directory entries in physical order. The locally inspected Commons Compress 1.28.0 `ZipArchiveInputStream` documentation says streaming omits external attributes. Those attributes matter for rejecting Unix symlinks. Check original names before any library path rewriting, verify relevant local and central metadata agree and reject ambiguous or unsupported entries before exposing their contents.

A ZIP reached through a compressor or another archive lacks direct file access. Buffer only that ZIP's encoded bytes in bounded seekable memory, with a separate shared 64 MiB ceiling for all active nested ZIP buffers. Fail with a limit diagnostic before exceeding it. Release each buffer on unwind. This trades support for large embedded ZIPs for reliable metadata checks and no temporary files. Plain root ZIPs, gzipped members inside ZIP and compressed TAR streams need no such buffer.

### Account for work across the traversal

The [limits](specs/resource-containers/spec.md) are starting defaults for the proposal, independent of any corpus measurements. Use positive decimal integers, depth up to 64 and positive signed 64-bit counts for entries and bytes. Reject overflow before opening input. Count active compressors and archives, excluding the plain leaf. Reset depth on return to a parent. Never reset entry and expansion counters between siblings.

Charge actual bytes at each layer before handing them to the next layer. Probe and replay above the counter. Charge a plain root once, and charge each regular archive member and compressor output once, including bytes read while draining or skipping. A gzip-wrapped TAR therefore charges both the TAR stream and the regular member data. Do not charge a plain leaf again. Reserve at most the remaining budget per read and distinguish exact EOF from excess with a one-byte probe. Compare before adding to avoid counter wraparound. Stop before delivering an excess byte.

Guard decoder memory separately from byte counts, especially XZ dictionary allocation and ZIP central-directory metadata. Bound decoder settings, preflight ZIP directory size and entry count before allocating the index, and reject excessive or inconsistent metadata. Avoid allocating buffers based on untrusted declared payload sizes. Partial results are possible on late failures.

### Keep command output reproducible

Use the existing runner for argument parsing and diagnostics. Validate the complete invocation before opening a file. Parse each repeated `--member` as one literal archive name. Use the same traversal for Java and CLI listing. Write the layer chain followed by tab-separated ordinal/name pairs. A plain leaf adds no step to a nonempty chain. Emit `plain` for zero layers. Check output errors, sanitize untrusted diagnostic fields and avoid printing record contents.

For example, given a ZIP with a directory followed by a gzipped word list, the following commands have different costs.

```sh
LinguaBGInterchange inspect --input sample.zip
LinguaBGInterchange list --input sample.zip --member data/words.gz
```

Here `LinguaBGInterchange` stands for the documented Java invocation. Inspection prints `zip`. Listing scans the archive and prints the three fields `zip+gzip`, `2` and `data/words.gz`. No record handler is registered.

## Risks / Trade-offs

- **An arbitrary binary prefix can resemble a container.** Document explicit plain mode and test misleading suffixes and valid signatures with invalid bodies.
- **Inspection can succeed before listing fails.** Document the stopping point in help and demonstrate it with a damaged member.
- **Nested ZIP buffering adds a separate limit.** Document the ceiling, report its cause distinctly and test it with a reduced internal budget.
- **Automatic recursion costs time even for a narrow selection.** Use shared limits and explain that filtering only controls delivery.
- **Runtime paths can become incomplete.** Replace two-JAR examples and process-test paths with the resolved runtime dependency set.

## Migration Plan

Update the Interchange POM, descriptor, command help, process tests and launch documentation together. Existing callers can retain their record handlers. Scripts that compare exact usage strings need the new text. To roll back before release, revert the container API, dependencies, commands and associated documentation as a unit. No data migration is needed.
