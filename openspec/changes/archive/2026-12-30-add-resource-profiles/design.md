# Design

## Context

See [the proposal](proposal.md#why) for motivation. The local provenance implementation builds a typed reader and a single streaming writer in [Extraction](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/Extraction.java). [ExtractionRun.payload](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ExtractionRun.java) resets the input counter per visit. Its transform receives only a value and an emitter. That interface cannot detect a second member or an empty payload. The current [CLI](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/internal/CommandRunner.java) handles discovery and inventory only.

## Goals / Non-Goals

Compile a small, reviewable profile once and reuse it across independent runs. Keep record order and spelling stable for downstream processing. Project one homogeneous input layout per run. Separate runs can use the same target names to align different source layouts. Deciding what those names mean, minting linguistic identifiers and reconciling records belong downstream.

## Decisions

### 1. Use a closed JSON document

Reuse the strict document reader and immutable JSON model. YAML would add a parser and interpretation rules. Executable configuration would require a trust model. Read at most 1 MiB plus one overflow byte including outer whitespace, with maximum depth 32. Require a single object, reject duplicate decoded keys, then validate the entire tree against the [profile requirements](specs/resource-profiles/spec.md) before opening any extraction stream. Treat property names as case-sensitive. For integer fields accept decimal integer tokens only, checking range before conversion.

| Section | Version 1 values and defaults |
| --- | --- |
| Root | Required `schemaVersion` 1, `id`, `version`, `resource`, `input`, `fields`. Optional `container`. |
| Labels | Profile id and version, `resource.id` and optional resource `release`, `sourceRef`, `rightsRef` use `[A-Za-z0-9][A-Za-z0-9._-]{0,127}`. References are opaque labels. |
| Container | Optional `outer` in `AUTO` (default), `PLAIN`, `GZIP`, `BZIP2`, `XZ`, `ZIP`, `TAR`. Optional `members` is an outermost-first array of exact nonempty names, default `[]` for all. Optional limits default to `maxDepth` 8, `maxEntries` 100000 and `maxBytes` 8589934592. |
| Input | Required `format`. Optional `maxRecordBytes` defaults to 8388608. `text`, `csv` and `tsv` accept boolean `stripInitialBom` default false. Only `csv` and `tsv` accept boolean `header` default false and `maxFields` default 65536. |
| JSON input | `json` and `jsonl` accept `maxDepth` default 128. Only `json` accepts `mode`, either `DOCUMENT` (default) or `ARRAY_ELEMENTS`. JSON Lines retains one value per line. |
| Fields | Nonempty array. Each object has one nonblank unique `target` and one selector. Use `line: true` for text, positive one-based `index` up to effective maxFields for positional rows, or nonempty `column` with headers. JSON `path` consists of literal keys and zero-based indices through 2147483647. `[]` selects the record. |

Profiles can tighten existing budgets. Raising limits requires a separate design for caller control. Keep the output codec fixed to JSON Lines with default depth and byte limits, including the projected object wrapper. This gives downstream tools one record boundary and preserves nested values. No additional library, module export or change to the Java 21 target is needed.

### 2. Make the same mapping available from Java and the CLI

Proposed public surface in the existing exported Interchange package:

- `ResourceProfile.load(InputStream)` borrows the stream and returns an immutable validated profile. Expose a checked profile error with a bounded category for invalid documents. Preserve underlying I/O errors separately.
- `ResourceProfiles.run(profile, source, data, report)` takes a `ResourceSource` and two borrowed `OutputStream` instances and returns `ExtractionSummary`. An overload accepts the existing extraction mode and nullable software revision. Default to SUMMARY and null. Reject identical destinations before I/O. Callers remain responsible for wrapper aliases, stable source contents, closing both streams and discarding partial results.
- Dispatch once by built-in input type to a typed plan for `String`, `DelimitedRow` or `JsonValue`. Use the same typed codec lookup and failure propagation as public `Extraction.run`. Build an ordered object from decoded strings or selected immutable JSON values. Resolve all selectors before emission. Use an iterative path walk, with no wildcard, coercion or fallback. Repeated source selections under different targets are legal.

For example, save this synthetic profile as `words.json`.

```json
{
  "schemaVersion": 1,
  "id": "demo-bg",
  "version": "1",
  "resource": {"id": "demo", "release": "v1"},
  "container": {"members": ["data/words.tsv"]},
  "input": {"format": "tsv", "header": true},
  "fields": [
    {"target": "form", "column": "word"},
    {"target": "tag", "column": "pos"}
  ]
}
```

With the packaged launcher, pass these arguments.

```text
extract --profile words.json --input words.zip --output words.jsonl --report run.jsonl
```

For a member containing `pos\tword\nN\tезик\n` (escapes denote tab and LF), expect one LF-terminated line.

```json
{"form":"език","tag":"N"}
```

The summary counts one payload, two decoded inputs, two completed, one filtered and one accepted. The data contains no report metadata.

### 3. Give each payload its own header state

Add a package-private adapter around the existing transform with a per-visit factory and an end-of-payload check. Public `Extraction.run` keeps using its supplied transform across visits and a no-op end check. Never key state by member name, which can repeat. A second traversal to discover headers would duplicate work and risk reading different bytes.

Create fresh projection state after each payload event. Validate all header names and resolve the requested indices once on the first callback. Return normally without emitting so the existing filter accounting applies. Permit extra cells. Require all selected indices on subsequent rows. Run the end check after normal reader completion, before clearing the active payload. A missing header on empty input fails there with no active input. An empty archive with no selected visits retains existing traversal behavior.

Raise a checked mapping exception with a bounded category at stage `TRANSFORM` for a bad header or missing field. Preserve reader, writer and report failures at their original boundaries. Retain one header lookup, the profile, current record and bounded output state per run. Never retain callbacks or mutable state across runs.

### 4. Bind the effective mapping to existing provenance

Use the [version 1 report](../../../lingua-bg-interchange/README.md#version-1-report) unchanged. Follow the [profile digest rules](specs/extraction-provenance/spec.md) so cosmetic profile edits do not create different transformation identities. For the example the exact bytes hashed are the following UTF-8 line without its LF.

```json
{"schemaVersion":1,"header":true,"fields":[{"target":"form","column":"word"},{"target":"tag","column":"pos"}]}
```

Map profile id, version and this digest to the transform declarations. Map resource labels independently. Existing settings already cover traversal, selector digest, codecs and transform identity. Keep the original profile separately for replay. A raw file digest would vary with formatting, and embedding the file would disclose private selectors.

### 5. Separate command validation, extraction and publication

Extend the existing command dispatcher with an exact `extract` grammar. Use distinct local regular input and profile files, existing destination directories and fresh file names. Reject aliases using resolved parents and file identity checks for existing paths. Treat dangling destination symlinks as occupied. Reject invalid arguments and profile content with status 2. Return 1 for I/O and processing errors. Use fixed diagnostics without raw library messages.

After preflight, stage data in a private temporary file in the data directory. Create the report with exclusive creation and restrictive access where supported. Close both owned streams, preserving primary exceptions, before publishing data with a no-replacement operation. For example, create a hard link to the completed sibling under the requested name and unlink the staging name. Fail closed if safe publication is unavailable. Clean up only the owned temporary name. Retain the report if processing fails. A successful report describes the runner and can precede a later storage error. Require exit 0 and both files for downstream consumption. Direct writes to the final data name could expose a plausible partial dataset.

## Risks / Trade-offs

- [Header drift] → Resolve each visit independently and stop at the first missing selection. Review profiles against trusted layouts.
- [Large or repeated projections] → Reuse immutable subtrees and enforce writer limits while encoding. A valid input near the limits can fail on output. Exercise this with constrained-heap tests.
- [Report disclosure] → Keep SUMMARY as the default. Limit access even to summaries because labels and fingerprints can identify sources.
- [Filesystem guarantees] → Use stable, caller-controlled directories. File pairs have no atomic publication guarantee. An interruption may leave an incomplete report or temporary file. Document cleanup and the success check.

## Migration Plan

1. Reconcile the current local extraction-provenance work with the target branch. Verify the existing extraction suite before adding the adapter.
2. Ship profiles as an additive API and CLI command. Update consumers that compare help or usage verbatim. Existing formats, traversal options, public transform signatures, dictionary UIDs, lemma order, persistence and report schema stay unchanged.
3. To roll back, return to existing Java transforms and the earlier command set. Preserve profiles alongside their input references for replay. Existing version 1 readers can still consume stored reports.
