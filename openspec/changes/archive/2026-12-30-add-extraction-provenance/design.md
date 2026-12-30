# Design

## Context

The [proposal](proposal.md) builds on the Java API at `91f7ffe`. [Traversal](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/internal/Traversal.java) uses a seekable channel for root ZIP files, validates unselected members and lends payload streams only inside callbacks. [RecordTransform](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordTransform.java) can emit zero or more values. [RecordPipeline](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordPipeline.java) finishes after the whole producer returns. These boundaries determine what the runner can observe.

## Goals / Non-Goals

Trace one local extraction, preserving source and output formats. The association is between one input callback and the outputs it synchronously emits. It does not establish semantic equivalence, identify lexical entities or describe a transform that joins several inputs. A content digest identifies bytes. Keep distinct release and rights references even when files are identical.

Version 1 uses the five built-in formats. This lets the runner construct the actual codecs from recorded settings. Custom providers would require a reliable way to declare their settings and versions. Leave that extension and declarative source profiles for later changes.

## Decisions

### Add an opt-in runner in the existing exported package

Propose a static `Extraction.run(ExtractionRequest<I,O> request, RecordTransform<I,O> transform, OutputStream data, OutputStream report)` returning an immutable successful summary and propagating failures. Keep both streams open. The request holds the following inputs.

| Input | Meaning |
| --- | --- |
| Source and selection | `ResourceSource` and `ContainerOptions` for one stable regular file |
| Reader and writer | Exact typed format keys and separate input and output codec options, allowing different JSON modes |
| Declarations | Required resource and transform IDs, optional release, source reference, rights reference, transform revision, transform-settings SHA-256 and software revision |
| Reporting | `SUMMARY` by default, `RECORDS` only by explicit selection |

Resolve both sides from [BuiltInFormats](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/BuiltInFormats.java) before I/O. Validate declarations, nulls and distinct destination instances. Require fresh destinations independent of the source and each other. Aliasing through different wrappers cannot generally be detected. Callers must avoid opening a destination over the input. Reject invalid requests before starting a report.

Keep existing registry and pipeline signatures unchanged. A wrapper outside the runner could count bytes but could not distinguish a filtered input from a failed transformation. Embedding provenance in each output record would alter text and table schemas. Instead write a separate JSON Lines stream via the existing `JsonFormats.JSONL` session with its own default limits. The data stream may use any supported encoding options.

### Report version 1

Use one report stream per invocation. Every object carries `schemaVersion` (integer 1), `runId` (fresh UUID string), `seq` (one-based integer) and `event` (one of the names below). Use ISO-8601 UTC instants, lowercase hexadecimal SHA-256 strings and checked nonnegative long counters. Unknown nullable fields contain JSON null. This table defines the remaining fields.

| Event | Fields and semantics |
| --- | --- |
| `start` | `startedAt`, `mode`, `declared`, `runtime`, `settings`, `configSha256`. Always first. |
| `source` | `inputBytes`, `inputSha256`. Once, after the entire original file has been hashed. |
| `payload` | `payload` (selected visit number), `steps` (ordered array of layer and position pairs). Once per selected payload, including empty ones, in RECORDS only. |
| `record` | `payload`, `input`, `firstOutput`, `outputCount`. One per completed input in RECORDS only. |
| `success` | `endedAt`, `totals`, `outputBytes`, `outputSha256`. Last, after successful data session cleanup. |
| `failure` | `endedAt`, `totals`, `stage`, `reason`, `position`. Last when a failure can be reported. No finalized output fields. |

Use `declared` keys `resourceId`, `release`, `sourceRef`, `rightsRef`, `transformId`, `transformRevision`, `transformSettingsSha256` and `softwareRevision`. Apart from the digest, accept only opaque labels matching `[A-Za-z0-9][A-Za-z0-9._-]{0,127}`. Keep detailed citations, URLs, credentials, licences and configuration files in caller-controlled storage. In `runtime` include `javaVersion` and `interchangeVersion` from available runtime metadata. Use null if no build version is present. Never infer Git state from the working directory.

In `steps`, each object uses `layer` (lowercase mode) and `position` (one-based archive entry or null for a compressor). A plain file has an empty list. Copy only those fields from [ResourceLocation](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceLocation.java). The root digest plus ordered steps locates the member without recording its name. For RECORDS, add the reader settings and the one-based logical input position to interpret a source record. A run ID groups events within an attempt and is never a durable lexical identifier.

### Fingerprint observed bytes and settings

Use JDK SHA-256 and fixed-size buffers. Hash the entire original regular file sequentially before traversal, including archive metadata. Hashing reads made by ZIP traversal would count seeks and repeats. Compare file size, last modification time and file key when available before and after the pass and again just before the producer returns. Compare the observed byte count with the original size. Fail on detected changes, without finalizing the writer. An immutable source is a precondition. These checks do not prove immutability against undetected replacement. The extra pass is outside the expanded-byte budget and reads no decoded records.

Wrap the data destination before opening the writer. Count and hash bytes after successful writes, including delimiters, escaping and final framing. Use a single counting path for bulk and single-byte writes. Report a final digest only when the data pipeline returns successfully. It covers bytes submitted during this operation, before any caller-side compression or other wrapping. The caller owns durable storage, final flush and close. A failed operation can leave partial bytes of unknown length.

For `settings` use the following fixed field order. Serialize compact UTF-8 with no LF, using ordered JsonValue objects, uppercase enum names, JSON booleans and base-ten integer tokens. Use the existing JSON encoder for string escaping.

1. `container` contains `outer`, `maxDepth`, `maxEntries`, `maxBytes`, `selectorSha256`. Hash the compact UTF-8 JSON array of exact ordered selector strings, including the empty array for select-all. Do not write those strings to the report.
2. `reader` and `writer` each contain `format`, `encoding` (UTF-8), `maxRecordBytes` and applicable options only. For text and tables use `maxFields` for tables and `stripInitialBom` on input. For JSON formats use `maxDepth` and, for json only, `mode`.
3. `transform` contains `id`, `revision` and `settingsSha256` copied from the declarations.

Hash exactly this settings object for `configSha256`. Exclude timestamps, run ID, report detail, source identity and software metadata. Hashing caller declarations cannot verify arbitrary transform code. Keep the actual transform, private selectors and code revision separately for replay.

### Track events at synchronous boundaries

Use one context per invocation on the caller's thread. Drive one data session with a producer spanning the entire visit. Increment `payloads` on visitor entry. Reset local input numbering and clear the active location on visitor exit. Increment `decoded` on each reader callback. Take the next global output position before invoking the transform. Increment `accepted` only after downstream acceptance returns. Increment `completed` after normal transformation and `filtered` only when that completed input emitted nothing.

These five counters form `totals`. At success, decoded equals completed. In RECORDS, the sum of output counts equals accepted, positive ranges are contiguous and the number of zero ranges equals filtered. Empty inputs, unselected members and malformed rows are separate cases. An unread remainder has no inferred count.

For example, the following synthetic projection omits common envelope fields. TAR entries 1 and 3 share a name. The first input is filtered, the second yields two outputs and the next member yields one.

```json
{"event":"payload","payload":1,"steps":[{"layer":"tar","position":1}]}
{"event":"record","payload":1,"input":1,"firstOutput":null,"outputCount":0}
{"event":"record","payload":1,"input":2,"firstOutput":1,"outputCount":2}
{"event":"payload","payload":2,"steps":[{"layer":"tar","position":3}]}
{"event":"record","payload":2,"input":1,"firstOutput":3,"outputCount":1}
```

Record ranges take constant space even for a large expansion. They refer to acceptance, including a buffered JSON document. Only success confirms the complete output. The runner does no normalization, UID assignment or lemma grouping.

### Preserve failures without leaking input

Capture the innermost failing stage before unwinding. Use `SOURCE`, `TRAVERSAL`, `READ`, `TRANSFORM`, `WRITE`, `FINISH` or `CLEANUP`. Adapt the writer at its open, accept, finish and release boundaries. Preserve the existing pipeline's suppression and termination behavior. Classify codec errors by [RecordFormatException.reason()](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordFormatException.java) and other failures as `SOURCE_CHANGED`, `IO` or `RUNTIME`. Do not parse exception messages. Do not label an unselected member's traversal error with the last completed location.

In SUMMARY, `position` is null. In RECORDS use an object with nullable `payload`, `input`, `attemptedOutput`, `firstOutput` and `outputCount`. Include only known coordinates. An interrupted transform reports the partial range already accepted and gets no completed event. A codec error before callback entry uses the reader's exception position. Failure during finish need not belong to an input.

Write the terminal event only after data cleanup. If the report stream fails at any point, mark it unusable immediately and never append a repair event. Propagate that failure or suppress it on the earlier processing exception. Reject a missing, malformed or inconsistent terminal sequence as incomplete. A caller must also check the call result and storage outcome, since an underlying write may throw after making bytes visible.

## Risks / Trade-offs

- **Restricted source order and membership.** Default to SUMMARY. Only enable RECORDS when retaining ordering and positions is permitted. Hashes and labels can still identify resources. Treat reports as controlled artifacts.
- **Extra I/O and report volume.** The fingerprint pass reads the whole source. RECORDS adds one event per completed input. Existing uninstrumented calls incur neither cost.
- **Two outputs can diverge after failure.** No cross-stream atomicity is promised. Stage files privately and use the completed pair only after both streams close successfully.

## Migration Plan

Add the runner under the current exported package with no dependency or CLI changes. Document version 1 and include a runnable example in the developer guide. Existing applications can opt in per run or revert to direct pipeline calls. Preserve old reports with their original schema version.
