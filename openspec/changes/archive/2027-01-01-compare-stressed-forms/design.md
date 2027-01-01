# Design

## Context

A3 (ed068ef) passes each payload from StressInput to StressCounts, which discards each analysis after counting. ReviewBindings checks either verification or counting permissions. Neither authorizes comparison. M1 (25d369a) already measures whole artifacts and confirms closed files. Its inventory describes one collection and cannot represent a directional decision. See [proposal](proposal.md).

## Goals / Non-Goals

Share classification without changing the memory cost of counting. Separate the vocabulary from the directional stress rule so a later inventory comparison can use unmarked keys. Keep the vocabulary private to a call. No public observation stream, persistent index or new interchange format.

## Decisions

### Add a separate Audit operation

Expose StressComparison.compare(Request) returning an immutable Summary and a checked ComparisonException with code(). Use nested immutable Direct and Reviewed side types, direction, optional ordered role mapping, Limits and optional Findings(format, runDirectory). Copy collections of options. Use StressCoverage.Format and Summary for existing formats and occurrence totals. Provide a Java bundle recheck against the completion receipt. Keep all public types in the existing Audit export with JDK and Audit signatures only.

Dispatch leading compare before Commons CLI like stress. Follow [audit-findings](specs/audit-findings/spec.md). Keep A and B identities fixed when changing direction. Adding an RDF registry entry would affect legacy selection and putting evidence into AuditResult would break its numeric contract. Keep existing private JPMS requirements and POMs, Java 25 for Audit, Interchange and tests, Java 11 for Core. No WordEntry allocation, ID or UID changes, lemma ordering or serialization impact.

### Preflight one request across both sides

Use a distinct comparison policy in ReviewBindings alongside current policies. Reuse bounded pinned reads, profile validation and exact selector checks. Bind one target per side. The two roles reflect existing form and lemma projections. An explicit mapping asserts comparability for this request only. An arbitrary target name would permit unintended projections. Resolve original fields before mapping, even for reverse runs.

Apply [word-comparison](specs/word-comparison/spec.md) grants per input. Aggregate uses Destination.MEMORY and Evidence.NONE. Treat the run as private local storage like M1 with a persistent, non-outgoing, unshared destination. Request TRACE for source fingerprints and RETAIN for saved results on both sides, plus RECORD_LINKS for JSON Lines only. Keep pinned reviews for credit and notices. No outgoing export or redistribution is authorized. Direct sides assert caller permission for the chosen mode and never substitute for study review. Do not reuse the example.py --forms grants for positive A4 tests.

After both preflights measure all files, visit each once, then repeat measurements and stability checks. Extend the ArtifactPass checks to direct files with their initial measured identity as baseline. Preserve both sets of control file identities. Audit closes files it opens. The collection loader borrows caller streams. Traversal owns payloads. Scope counters, grants, dictionaries of keys and sessions to one run.

### Group before deciding

Factor StressCounts classification into synchronous internal delivery shared by counting and comparison. Preserve dispositions and feed one analysis per single candidate to the comparison collector. Pass location and per-payload record numbers only when authorized. Never capture the raw dictionary line. Collect all eligible groups in sorted maps per side keyed by language, mapped role and Core spelling. Store counts by complete position vector with [] for unmarked. Keep the exact trimmed marked strings for origin TSV deduplication, or links with observed candidates for JSON. Collect malformed reviews separately only for JSON. A3 retains only counters.

Walk marked origin groups in order and look up the target group. Compute inclusion and intersection over distinct nonempty vectors. Comparing occurrence counts would make duplicate support change a decision. Splitting a vector would make [1,3] agree with two separately accented words. Accumulate all five totals independently of output filtering. TSV preserves each supplied marked variant without inventing a preferred accent.

### Bound memory before adding evidence

Proposed Java limits and CLI defaults across both sides are 100,000 side-specific groups including review groups, 200,000 distinct group-pattern pairs, 200,000 distinct TSV candidates, 16 MiB retained UTF-8 text, 2,000,000 retained integer positions including mark indices and layer steps, 100,000 links and 8 MiB per encoded finding excluding LF. Count each stored value once per retained copy. Require positive limits. Use checked arithmetic and reject excess before insertion. Bound per-record expansion during encoding and propagate LIMIT through traversal and writer wrappers. Keep A3 reader and container bounds. These are data limits, not a JVM heap guarantee. Avoid unbounded caches and additional lists of serialized rows.

### Keep the data and report separate

Use one Interchange streaming session for JsonValue JSON Lines or single-field DelimitedRow TSV. Serialize one sorted group at a time. Fix decision field order as schemaVersion, kind ("decision"), from, language, role, spelling, decision, a, b. Each pattern contains positions, count, multiple and links. Links contain side, input, layers (kind and position), record, subrecord and candidate. Review rows carry schemaVersion, kind ("malformed"), side, candidate, marks (reason and nfdCodePointIndex), count and links. Keep volatile attempt IDs outside findings.

Use the side and input ordinal as a foreign key into report.json. Record sizes and hashes, pinned manifest and profile hashes and profile ID/version for collections. Direct inputs use version 1 built-in line or word mappings and explicit caller authority. Record comparison policy version 1 and applicable M0 version. Hash a fixed-order compact UTF-8 JSON representation of effective format, reader and container options including member selection, language, role, mapping, direction, mode and limits. Persist only the digest of private settings. Keep selection stable across root relocation.

Reserve a fresh directory exclusively after successful traversal and rechecks. Stream directly into its requested findings file without extra lexical scratch. Audit owns final flush and close. Count and hash framed bytes, then read back findings and the separate report using M1 fingerprint techniques. Write a completion receipt last with exclusive creation. Require complete receipt syntax and matching files on recheck. On failure invalidate any new receipt and remove only attempt-owned incomplete files where possible. A partial directory never proves success. This avoids replacing existing files or relying on two independent renames for atomic publication.

## Risks / Trade-offs

- A common spelling can represent unrelated senses → describe decisions as evidence about spellings only.
- Highly repeated words may exceed trace or per-row limits → fail the requested run explicitly. Defer disk-backed grouping to S1.
- Rechecking bytes cannot detect every transient edit → require stationary trusted inputs and private output parents throughout.
- An interrupted write may leave private incomplete files → require receipt verification and document cleanup before choosing a fresh destination.

## Migration Plan

Install the matching Audit build and regenerate the runtime path. Existing commands and data need no migration. Use separately reviewed fixtures for comparison. Roll back by restoring the prior Audit JAR and runtime path. Older builds cannot run compare or verify its new bundles.
