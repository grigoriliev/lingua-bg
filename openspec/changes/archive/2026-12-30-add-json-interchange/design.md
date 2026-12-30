# Design

## Context

See [the proposal](proposal.md) for scope. [RecordPipeline.run](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordPipeline.java) finishes one output session only after its producer returns. [RecordSession](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordSession.java) separates encoding from cleanup. These existing hooks let the JSON array writer postpone its closing bracket until the enclosing traversal has succeeded.

## Goals / Non-Goals

Preserve the structure and values of a bounded record. Permit streaming arbitrarily many records subject to the source's traversal limits. Round trips preserve number spelling and decoded strings. Formatting whitespace and original escape choices may change. Leave source-specific interpretation, expansion of embedded text such as CoNLL-U, and mapping to lexical entities to callers. No changes to Core IDs, grammar, lemma ordering or persistence.

## Decisions

### Define the record boundary explicitly

| Format and setting | Input record | Empty input | Successful output with zero records |
| --- | --- | --- | --- |
| `json` with `DOCUMENT` (default) | One complete root value | Error | Error |
| `json` with `ARRAY_ELEMENTS` | Each direct element | Error, while `[]` yields zero | `[]` |
| `jsonl` | One value per line, including an array | Zero records | Zero bytes |

Default document mode preserves an array that represents one linguistic record. Enable element mode explicitly for an array of independent entries. This avoids inferring meaning from shape. A [JSON Lines](specs/json-interchange/spec.md) line containing an array always yields one value.

### Keep the Java API independent of the parser

Use a sealed `JsonValue` type with immutable variants for ordered objects, arrays, strings, validated number tokens, booleans and a JSON null singleton. Defensively copy collections, retain insertion order and reject Java nulls. Validate names and strings for paired surrogates. Detect duplicate names while consuming tokens, before insertion into a map. Compare decoded names exactly without case folding or Unicode normalization. Validate the complete JSON number grammar before permitting any raw numeric token to reach a writer.

Add `JsonFormats.JSON` and `JsonFormats.JSONL` typed as `ResourceFormat<JsonValue>`. Provide default and configured `JsonFormats.registry(...)` factories using `JsonFormatOptions(mode, maxRecordBytes, maxDepth)`. Expose the combined registry through `BuiltInFormats.registry()` and an overload accepting both text and JSON options. Share package-private builder registration helpers with the family-specific factories. This keeps `TextFormats.registry()` at three entries and leaves all custom builders empty. The CLI uses the combined default factory. Keep the existing single JPMS export.

Example using the proposed Java API with a caller-provided source, selection and output stream.

```java
var formats = JsonFormats.registry(new JsonFormatOptions(
    JsonFormatOptions.Mode.ARRAY_ELEMENTS, 8 << 20, 128));
var lines = formats.reader(JsonFormats.JSONL).orElseThrow();
var array = formats.streamingWriter(JsonFormats.JSON).orElseThrow();
RecordProducer<JsonValue> records = emit ->
    source.visit(selection, (location, bytes) -> lines.read(bytes, emit));
RecordPipeline.run(records, array, output);
```

This produces one array across all selected payloads. The reader starts a new line count for each payload and the writer counts every emission across the session. Capture location in the visitor for diagnostics without retaining the borrowed input.

### Use a strict token parser inside bounded frames

Propose a direct `com.google.code.gson:gson:2.15.0` dependency with a non-transitive JPMS requirement on `com.google.gson`. The locally cached source includes strict token parsing and a configurable nesting limit. Verify module resolution and the exact behavior against fixtures before adoption. Avoid reflective object binding, generic floating-point conversion and exposing library tree types. A custom full JSON parser would add string, escape and number validation work to the existing framing logic.

Use the streaming token reader in strict mode on one bounded frame at a time. Consume numbers as token strings. The inspected Gson reader has a fixed lookahead for numbers. Check the proposed 512-character maximum on unquoted numeric tokens before parsing so an excessive token has a predictable limit diagnostic. Require end of frame after one value. Reject a UTF-8 marker before parser construction, malformed UTF-8 with a reporting decoder and lone surrogates after unescaping. Preserve U+FEFF inside strings.

- **Document.** Bound the complete input including surrounding whitespace, validate through EOF and deliver only after validation.
- **JSON Lines.** Scan bytes incrementally for LF, accepting CR only as part of CRLF. Count all bytes except the terminator. A trailing LF creates no additional record. Strict JSON parsing handles escaped newlines within strings.
- **Array elements.** Consume the outer brackets and separators independently of token parsing. Recognize direct boundaries only outside strings and nested structures. Track quotes and escaped backslashes across chunks. Bound bytes between outer separators including adjacent internal whitespace. Ignore framing whitespace outside the root array. Reject empty slots, trailing commas, missing closure and trailing data. Deliver at each valid separator without waiting for later elements.

Use positive byte and depth limits with defaults from the specification. A scalar has depth zero. Count each nested object or array in the record, excluding the framing array. Check depth before descending and use an explicit stack or a validated implementation ceiling to avoid call-stack exhaustion. Do not retain earlier records. A user callback retaining all values is outside the codec's memory bound.

### Finalize through the existing pipeline

Implement `StreamingResourceWriter<JsonValue>` for each key. The iterable bridge drives the same session. Encode a compact UTF-8 value into a bounded buffer before writing its separator or bytes. Escape strings with a JSON generator and preserve validated numeric tokens. Keep generator output isolated from caller streams.

- In document mode hold one encoded value until finish. Reject a second acceptance before emitting anything. An empty finish fails at record 1.
- In array mode write the opening bracket and first value on first successful acceptance, then a comma and value for each later record. Finish appends the closing bracket or writes the complete empty array.
- In JSON Lines mode write each validated value and LF immediately. Finish adds no bytes.

Cleanup releases private state without writing or flushing the destination. Do not allow automatic generator closure to repair an abandoned array. Prior output may be visible after failure. Calls run synchronously on the caller's thread, with separate parser, encoder and counter state for each invocation.

### Preserve diagnostic scope

Reuse `RecordFormatException`. Report malformed encoding and unpaired surrogates as `ENCODING`, grammar errors and duplicate names as `SYNTAX`, configured bounds as `LIMIT` and document output cardinality as `UNREPRESENTABLE`. Use record 1 for document input, the current physical line for JSON Lines and the current element position for arrays. Report faults after completed array elements at the next expected position. Avoid including raw tokens, key names, parser messages or payload excerpts in diagnostics. Translate parser failures only within the parsing boundary. Let caller I/O and callback exceptions propagate unchanged.

## Risks / Trade-offs

- **An oversized document requires a different framing choice.** Document element mode for large arrays and JSON Lines for independent records. Raising the per-record budget increases peak memory.
- **Some producers emit duplicate names or nonstandard numeric values.** Reject them explicitly to avoid silent data loss. Preserve examples as synthetic negative tests.
- **A failed stream can leave usable-looking bytes.** Treat successful return from the full operation as the completion signal. Verify a late archive failure leaves array output unfinished.
- **Runtime and discovery expectations change.** Test both launch paths and the exact [five-line listing](specs/resource-interchange/spec.md).

## Migration Plan

Update the Interchange POM, module descriptor, combined registry, CLI discovery tests and documentation together. Maven clients resolve the added dependency through the module POM. Hand-built paths must include Gson. Preserve the existing text factories. Before release, rollback can restore the text-only CLI factory and remove the JSON API, dependency and accompanying documentation together. No source data migration is required.
