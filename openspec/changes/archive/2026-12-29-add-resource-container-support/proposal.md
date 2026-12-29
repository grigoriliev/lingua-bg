# Proposal

## Why

A Bulgarian word list can arrive as a plain file, a compressed file or a member inside another archive. Interchange readers already accept byte streams, but each caller currently has to locate the right bytes and manage every surrounding container.

## What Changes

- Give Java callers sequential access to local files, GZip, BZip2 and XZ streams, ZIP and TAR archives and combinations such as TAR inside GZip or a gzipped member inside ZIP.
- Identify layers by content, allow an explicit outer layer, preserve nested member names and occurrence information, and support exact member selection.
- Bound traversal across the entire input. Reject unsafe paths and unsupported entries. Expose member bytes only during the visitor call and never extract files to disk.
- Add `inspect` for the outer layer chain and `list` for the ordered payload inventory. Keep container types separate from the record formats advertised by `formats`.

## Capabilities

### New Capabilities

- `resource-containers` covers local input, layer detection, bounded traversal, member selection, stream lifetime and inventory commands.

### Modified Capabilities

- `resource-interchange` extends CLI discovery and defines compatibility with the new commands.

## Impact

At `9b42bcb`, [ResourceReader](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceReader.java) borrows its input and [CommandRunner](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/internal/CommandRunner.java) accepts only `--help` and `formats`. Existing readers and writers retain their signatures and ownership rules. Core and Audit keep their current dependencies and behavior.

**BREAKING** Hand-built classpaths and module paths that contain only Interchange and Commons CLI must include the new compression dependencies. Help and usage text will change, including the exact strings asserted by current process tests. The packaged record registry remains empty.

This change covers local, read-only access. It excludes downloads, directory crawling, archive creation, filesystem extraction, record parsing, linguistic mapping and RDF generation. Verification uses synthetic fixtures.
