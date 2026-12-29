# resource-containers Specification

## Purpose

Let Java clients and command-line users locate and stream local linguistic data across compression and archive boundaries without unpacking it to disk.

## Requirements

### Requirement: Local input and layer recognition
Interchange SHALL accept local regular files. Automatic detection SHALL use content signatures for GZip, BZip2, XZ, ZIP and TAR, treating unrecognized bytes as plain. A caller MAY force the outer layer to plain or one supported container. An explicit container mismatch or a detected decoding error SHALL fail without falling back to plain.

#### Scenario: Equivalent payloads
- **WHEN** a caller visits identical binary data supplied plain, in each supported compressor, in a single regular ZIP or TAR member, and in a gzipped TAR
- **THEN** each visit yields one byte-identical payload, including any bytes examined during detection

#### Scenario: Misleading names
- **WHEN** automatic detection examines ordinary text named `words.gz` and a gzip stream named `words`
- **THEN** it treats the text as plain and decodes the gzip stream
- **AND** forcing plain on the second file delivers the original compressed bytes

#### Scenario: Invalid source
- **WHEN** a caller supplies a directory, missing file or unreadable file, or forces ZIP on ordinary text
- **THEN** the operation fails with an I/O diagnostic and delivers no payload

### Requirement: Ordered member traversal
The Java API SHALL visit regular payloads synchronously, depth first in archive order. Each location SHALL include the root path, ordered layers and each archive member's exact name and one-based entry position within its parent. Directories count toward positions but yield no payload. Traversal SHALL neither write extracted files nor interpret payloads as text.

#### Scenario: Compressed member and nested archive
- **GIVEN** a ZIP containing a directory, `data/a.gz` and `more.tar` containing `b`
- **WHEN** a client visits the ZIP
- **THEN** it receives the decompressed bytes at position 2 followed by the bytes at positions 3 and 1
- **AND** the locations retain the paths and respective chains `zip+gzip` and `zip+tar`

#### Scenario: Empty input
- **WHEN** a client visits an empty plain file, an empty ZIP and a ZIP with one empty regular member
- **THEN** it receives respectively one empty payload, no payloads and one empty payload

### Requirement: Exact member selection
Callers SHALL be able to filter leaf payloads by an ordered sequence of exact, case-sensitive member names, one per archive boundary. Compression adds no name. With no filter all leaves match. An explicit filter with no match SHALL fail after traversal. Selection SHALL affect delivery only, preserving all matching occurrences and enforcing validation and limits throughout.

#### Scenario: Repeated member names
- **GIVEN** a TAR with two entries named `данни/a` and one named `данни/A`
- **WHEN** a client selects `данни/a`
- **THEN** it receives both lowercase matches in order with distinct positions

#### Scenario: Nested selection
- **WHEN** a client selects `more.tar` then `b` in the nested ZIP example
- **THEN** only the inner `b` is delivered
- **AND** selecting just `b` fails because it omits the enclosing member

### Requirement: Borrowed payload streams
The visitor SHALL receive a stream confined to one payload and one callback. The traversal SHALL close its own resources on every exit. On normal callback return it SHALL consume any remainder under the same limits. On callback failure it SHALL propagate the original failure immediately without visiting another payload.

#### Scenario: Short read and retained reference
- **WHEN** a visitor reads one byte of a larger first member and returns
- **THEN** the next callback starts at the first byte of the next payload and a later read on the retained first stream fails with an I/O error

#### Scenario: Reader integration and failure
- **WHEN** a visitor passes the stream to an existing record reader whose callback throws an I/O exception
- **THEN** that exception reaches the caller, no later visitor runs and the source is released

### Requirement: Bounded processing
One operation SHALL share finite positive limits for active layer depth, cumulative archive entry count and cumulative expanded bytes. Defaults SHALL be 8 layers, 100000 entries and 8589934592 bytes. Count each compression output and each regular archive member's bytes at its own layer, or the root bytes for plain input. Include skipped and drained content. Replaying a detection prefix SHALL incur no second charge at the same layer.

#### Scenario: Exact boundaries
- **WHEN** a ZIP holds two plain three-byte files and the limits are one layer, two entries and six bytes
- **THEN** traversal succeeds even if the visitor reads neither stream
- **AND** reducing the byte limit to five or the entry limit to one fails even when only the first entry is selected

#### Scenario: Shared nesting budget
- **WHEN** a ZIP containing a gzipped member is visited with depth one
- **THEN** traversal fails before entering the gzip layer
- **AND** at depth two the byte budget includes both the member's compressed length and the decompressed output

#### Scenario: Invalid limits
- **WHEN** any limit is zero, negative or outside its supported numeric range
- **THEN** the configuration is rejected before the input is opened

### Requirement: Unsafe and unreadable entries
Traversal SHALL fail before exposing entries with absolute, drive-qualified, backslash, parent-traversal, empty or control-character names, archive links, special files, encrypted entries or unsupported encoding methods. A detected truncation or integrity failure SHALL stop traversal. Prior deliveries may remain visible. Entry names SHALL never be resolved as filesystem destinations.

#### Scenario: Unsafe or unsupported member
- **WHEN** traversal encounters `../words`, `/words`, a TAR symlink, an encrypted ZIP entry or an entry with an unsupported compression method
- **THEN** it fails without delivering that entry or later entries, even if the offending entry was filtered out

#### Scenario: Late corruption
- **WHEN** the final gzip checksum is invalid after an earlier valid member
- **THEN** traversal reports failure even if the visitor returned before the corrupt stream ended

### Requirement: Container inspection and inventory
The CLI SHALL accept `inspect --input PATH` and `list --input PATH`. Both accept optional `--outer auto|plain|gzip|bzip2|xz|zip|tar`, `--max-depth N`, `--max-entries N` and `--max-bytes N`. Only `list` accepts repeated `--member NAME` in selection order. Successful commands SHALL emit UTF-8 lines with LF endings and no payload bytes or header.

#### Scenario: Inspect outer layers
- **WHEN** the user inspects plain text, gzipped text, a gzipped TAR or a ZIP with compressed members
- **THEN** the respective single output lines are `plain`, `gzip`, `gzip+tar` and `zip`
- **AND** inspection stops at the first archive or plain payload without validating the remainder

#### Scenario: List nested payloads
- **WHEN** the user runs `list` on the nested ZIP example
- **THEN** each line starts with the layer chain followed by tab-separated position and name pairs from outermost to innermost
- **AND** the lines are `zip+gzip\t2\tdata/a.gz` and `zip+tar\t3\tmore.tar\t1\tb` where `\t` denotes a tab
- **AND** adding `--member more.tar --member b` emits only the second line

#### Scenario: No archive boundaries
- **WHEN** the user lists a plain file, a gzip stream containing plain data or an empty ZIP
- **THEN** the results are respectively one `plain` line, one `gzip` line and empty output

#### Scenario: Command errors
- **WHEN** a required option is missing, an option is unknown, a non-repeatable option is repeated or a value is invalid
- **THEN** the CLI exits 2 with usage on standard error and empty standard output

#### Scenario: Processing failure
- **WHEN** opening, decoding, selection, entry validation or a processing limit fails
- **THEN** the CLI exits 1 with a concise reason on standard error, without a stack trace or payload data
- **AND** completed inventory lines may remain on standard output and no success summary is emitted

#### Scenario: Inspection before late failure
- **GIVEN** a ZIP with a recognizable header and a member with an invalid CRC
- **WHEN** the user inspects the ZIP and then lists it
- **THEN** inspection succeeds with a single `zip` line and listing exits 1 with an integrity diagnostic

### Requirement: Embedded ZIP capacity
ZIPs inside another layer SHALL share an additional limit of 67108864 bytes of simultaneously retained encoded ZIP content per traversal. This limit SHALL exclude the original local file and release each embedded ZIP's allowance when its visit ends. An excess SHALL fail with a distinct limit diagnostic without using disk storage.

#### Scenario: Root and embedded ZIP
- **WHEN** a ZIP larger than 64 MiB but within the other limits is supplied first as a local file and then as a member of a TAR
- **THEN** the root ZIP can be visited and the embedded copy fails before its entries are delivered

#### Scenario: Independent siblings
- **WHEN** a TAR contains two separate 40 MiB ZIP members within the other budgets
- **THEN** each can be visited in turn because the first one's allowance is released before the second begins

#### Scenario: Nested ZIP link
- **WHEN** a ZIP member inside a TAR has a central directory that marks an entry as a symbolic link
- **THEN** traversal rejects that entry before delivering it or reading any link target
