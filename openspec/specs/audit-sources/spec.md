# audit-sources Specification

## Purpose

Let curators reproduce a reviewed collection of local payloads offline and check the evidence that identifies each input and completed run.

## Requirements

### Requirement: Ordered collection declaration
Audit SHALL publish a closed version 1 JSON schema and load one strict UTF-8 collection with a stable collection ID, pinned revision or release and nonempty ordered inputs. Each unique input ID SHALL bind a relative artifact path, exact source identity, digest-pinned M0 declaration and digest-pinned version 1 resource profile, language, fields and encoding. All SHA-256 values SHALL be 64 lowercase hexadecimal digits.

#### Scenario: Either audit side
- **WHEN** Java callers load separate left and right collections containing the same input ID
- **THEN** each immutable collection retains its own order, identity and bindings and both supplied streams remain open

#### Scenario: Invalid collection
- **WHEN** input exceeds 1 MiB or 32 nested containers, has BOM, bad UTF-8, duplicate keys or IDs, unknown members, trailing data, invalid types, missing pins or unsupported encoding
- **THEN** loading fails with INVALID_COLLECTION before resolving references and leaves the borrowed stream open
- **WHEN** the integer schema version is unsupported
- **THEN** loading fails with UNSUPPORTED_VERSION

### Requirement: Local inputs only
Audit SHALL resolve explicit file references beneath a supplied stable local root, without discovery, remote access or following symbolic links. Reject ambiguous paths, escapes and nonregular inputs. Audit SHALL close every file it opens on all exits.

#### Scenario: Unsafe or unavailable input
- **WHEN** a reference is absolute, drive-qualified, a URI, contains backslashes or has an empty, dot or parent component
- **THEN** the collection is invalid and no reference is opened
- **WHEN** a required file is missing, a directory, unreadable or reached through a symbolic link
- **THEN** verification fails with INPUT_IO without following a link or trying another location

### Requirement: Review before artifact access
Audit SHALL check every declaration and profile against its byte pin, validate both formats and require exact identity and mapping agreement. Before accessing any artifact or creating output it SHALL check each entry independently under M0 for the requested language, fields, operations, destination and evidence. A profile, licence, family or matching digest SHALL confer no permission.

#### Scenario: Replaced declaration or profile
- **WHEN** the review file or profile changes while the collection stays fixed
- **THEN** verification fails with BINDING_MISMATCH before artifact access even if the new JSON is valid

#### Scenario: Same bytes in two releases
- **WHEN** a release 2 input points at a correctly pinned release 1 declaration with the same artifact hash
- **THEN** verification fails with SOURCE_MISMATCH
- **WHEN** each input has its own matching review
- **THEN** the two identities, rights references, credit, notices and policy decisions remain separately attributable

#### Scenario: Conflicting mapping
- **WHEN** a pinned profile disagrees with the resource ID, release, declared review reference or requested field targets
- **THEN** verification fails with BINDING_MISMATCH before accessing the artifact

#### Scenario: Later refusal takes precedence
- **GIVEN** a missing first artifact and a later unresolved review or forbidden field
- **WHEN** the collection is verified
- **THEN** Audit returns REVIEW_REQUIRED or FIELD_FORBIDDEN respectively, touches neither artifact and creates no destination

### Requirement: Whole artifact verification
Audit SHALL stream each original file to EOF in bounded memory, count its bytes and compare its SHA-256 with the reviewed digest. Every file MUST pass before any container is decoded. Each attempt SHALL verify afresh and reject detected changes through completion. Results SHALL describe only that attempt.

#### Scenario: Changed archive
- **WHEN** a byte changes outside the selected ZIP member or a same-length replacement differs from the reviewed bytes
- **THEN** verification fails with DIGEST_MISMATCH even if all selected content is identical and no traversal starts

#### Scenario: Repeat or concurrent use
- **WHEN** a file is replaced after a successful run and the same declaration is reused
- **THEN** the next run checks the new bytes independently and a mismatch yields no completed inventory
- **AND** concurrent attempts on separate roots and destinations share no grants, counters or results

#### Scenario: Large and empty artifacts
- **WHEN** a plain file larger than the heap and an empty plain file both match their declarations
- **THEN** the byte counts and hashes match independent measurements and both files contribute a payload

### Requirement: Reproducible selection
Audit SHALL apply the pinned profile's container settings and exact member chain in collection order under existing traversal limits. Preserve every matching leaf in archive order. Identify occurrences by collection, input and ordered layer kinds and archive positions. Inventory SHALL contain source-level selection evidence only, without decoding lexical records.

#### Scenario: Relocated checkout
- **GIVEN** a word list, a ZIP selecting bg.dic and an unrelated file
- **WHEN** a curator copies the declared inputs and metadata to another directory and verifies offline with the same settings
- **THEN** both runs yield byte-identical ordered inventories of the same two payloads, with independent attempt IDs
- **AND** modifying or deleting the unrelated file has no effect

#### Scenario: Repeated member names
- **WHEN** two files select the same nested member name and one contains that match twice
- **THEN** three occurrences remain distinct by input and archive positions, even if all bytes match

#### Scenario: Selection failure
- **WHEN** an input yields no payload, an explicit selector misses, a traversal limit is exceeded or a late archive integrity check fails
- **THEN** verification fails with SELECTION_FAILED and no complete result is available

### Requirement: Private attempt evidence
Audit SHALL return a bounded status for every attempt and record a versioned report for admitted runs when writable. Bind the attempt ID to the collection digest, declared tool revision, runtime, tool JAR digests, path-free command, scope and policy versions, encoding, declaration and profile hashes, effective configuration hash and verified source sizes and digests. Preserve rights by pinned reference. Failures SHALL never claim unverified facts.

#### Scenario: Compare two attempts
- **WHEN** only the selected member changes in a newly pinned profile
- **THEN** the profile and configuration hashes change while the source byte identity remains the same

#### Scenario: Restricted evidence
- **WHEN** an authorized source-level inventory excludes record evidence and a later input fails with private text
- **THEN** the failed attempt records only safe metadata and a bounded failure code
- **AND** no lexical content, record order, record links, record positions, paths, member names, exception details or free-text obligations reach diagnostics, reports, inventory or scratch files

#### Scenario: No writable evidence
- **WHEN** preflight refuses a request or reporting is impossible
- **THEN** the caller receives a safe failure without a successful report or fallback to an unscoped operation

### Requirement: Closed output verification
Audit SHALL create a fresh run directory and verify both closed UTF-8 JSON Lines files against their expected byte counts and SHA-256 digests before issuing a separate completion receipt. Java callers SHALL be able to recheck the receipt, inventory and report together. A completed run requires matching identities, counts, hashes and terminal success.

#### Scenario: Complete run
- **WHEN** both files pass independent readback
- **THEN** the receipt binds both hashes and sizes to the successful attempt and the Java recheck succeeds

#### Scenario: Partial or changed output
- **WHEN** writing, closing or readback fails, either file is truncated or substituted, or the receipt is absent or invalid
- **THEN** the bundle cannot pass completion checks even if the report ends in success

#### Scenario: Existing destination
- **WHEN** a run directory already exists
- **THEN** Audit reports OUTPUT_IO and leaves its contents untouched

### Requirement: Local verification command
Audit SHALL expose equivalent Java and packaged CLI verification on the classpath and module path. Accept `source verify --collection FILE --root DIR --run DIR` in that order. Existing declaration-only commands, top-level help, version and legacy Turtle behavior SHALL remain unchanged.

#### Scenario: Verified selection
- **WHEN** the example verifies successfully
- **THEN** the CLI prints only VERIFIED followed by LF to stdout with empty stderr and status 0

#### Scenario: Rejected attempt
- **WHEN** valid syntax leads to a digest mismatch
- **THEN** status is 1, stdout is empty and stderr contains only DIGEST_MISMATCH followed by LF
- **AND** other verification failures use the same framing with their respective safe codes

#### Scenario: Usage error
- **WHEN** verify receives missing, repeated, misplaced or extra options, stdin or URL arguments
- **THEN** status is 2 with empty stdout and one verification usage line on stderr before any access
