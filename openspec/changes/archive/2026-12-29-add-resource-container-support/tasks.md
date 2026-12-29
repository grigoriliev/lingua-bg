# Tasks

## 1. Local input and ownership

- [x] 1.1 Resolve and pin Commons Compress and XZ in the Interchange POM and module descriptor. Verify the Java 21 dependency tree and packaged module resolution. Update the module README's runtime path and process-test launcher to include all required JARs. Run the existing CLI tests on the new path.
- [x] 1.2 Introduce the exported local source, immutable options, location and visitor API from the [design](design.md). Document borrowed streams in Javadoc. Test plain, empty, missing, unreadable and directory inputs with synthetic fixtures.
- [x] 1.3 Implement shared depth, entry and expanded-byte accounting before enabling nesting. Test positive defaults, exact EOF, overflow, excess by one byte, no double charge on prefix replay and invalid settings before file access.
- [x] 1.4 Exercise a client-defined record reader inside a visitor. Verify identical bytes, callback exception identity, release on failure, stream invalidation after return and independent repeated visits. Include a working Java example in the module README.

## 2. Detection and compression

- [x] 2.1 Implement bounded content detection, explicit outer mode and the inspection stopping point. Document supported signatures and ambiguity. Test short prefixes, empty TAR, misleading suffixes, explicit plain and mismatched forced modes.
- [x] 2.2 Add GZip, BZip2 and XZ decoding with bounded decoder memory. Generate equivalent fixtures, including concatenated streams, and verify exact payloads, truncated streams, invalid checksums, decoder memory failures and layer accounting. Document the decoder limits.
- [x] 2.3 Verify that a partial read followed by a normal return still drains through the budget and detects trailer failure. Check that failed callbacks stop immediately and wrapper cleanup preserves the primary exception.

## 3. Archive traversal and selection

- [x] 3.1 Implement sequential TAR traversal and effective-name validation. Test directory positions, zero-length members, duplicate names, long names, unsafe paths, links, special files and truncation. Document accepted member types and the absence of filesystem extraction.
- [x] 3.2 Implement seekable root ZIP traversal in physical order. Check central and local metadata, directory bounds, original names, entry types, encryption, compression methods, actual lengths and CRC. Test empty archives, corrupt entries and ZIP symlinks before delivery.
- [x] 3.3 Add bounded seekable access for embedded ZIPs. Test exact and exceeded shared capacity, release between siblings, nested link rejection and root ZIP exemption against the [capacity scenarios](specs/resource-containers/spec.md). Keep generated large fixtures out of source control and document the separate 64 MiB ceiling.
- [x] 3.4 Compose the layers and exact member selector. Verify gzipped TAR, ZIP containing gzip, ZIP containing TAR, repeated selectors, Unicode names, duplicate matches, missing chains and all [traversal scenarios](specs/resource-containers/spec.md). Assert entry order, byte equality, sibling isolation and zero extracted files.
- [x] 3.5 Test shared limits on filtered, skipped and partially read entries. Verify that a rejected later member fails the operation even after a match. Document the selection rules, position numbering and cumulative byte accounting with a nested example.

## 4. CLI and compatibility

- [x] 4.1 Add the two commands and strict option parsing to the existing runner. Test missing values, unsupported modes, duplicate options, invalid numbers and repeated member names. Update exact help and usage assertions while retaining the [format discovery scenarios](specs/resource-interchange/spec.md).
- [x] 4.2 Verify the packaged commands on synthetic files. Assert exact UTF-8 output, LF and tab delimiters, empty results, diagnostics, statuses 0/1/2, retained lines after a late failure and successful inspection before a failed full listing.
- [x] 4.3 Update the root and module READMEs, ARCHITECTURE.md, DEVELOPMENT.md and relevant OpenSpec project context. Run the documented classpath and module-path examples, including XZ decoding, and verify the two launch modes agree.

## 5. Integration checks

- [x] 5.1 On JDK 21 run `mvn -f lingua-bg-interchange/pom.xml clean verify` and `mvn -pl lingua-bg-interchange -am clean verify`. Check nonzero passing tests, absence of sibling dependencies and unchanged exports. Compile the Java visitor example as an external named module.
- [x] 5.2 With compatible Simplicity run `mvn clean verify` at the root and the existing packaged smoke checks. Confirm Core and Audit targets, command output and dictionary compatibility. Report Audit's empty test phase and any environment gaps separately.
- [x] 5.3 Compare the diff and observed checks with both spec deltas. Verify that record registry behavior and reader/writer signatures remain unchanged. Run `openspec validate add-resource-container-support --strict` and `openspec validate --all --strict`.
