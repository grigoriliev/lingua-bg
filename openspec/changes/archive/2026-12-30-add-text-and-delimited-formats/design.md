# Design

## Context

The [proposal](proposal.md) adds the first packaged record handlers. At `2c1ef97`, [ResourceRegistry](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceRegistry.java) keys handlers by identifier and exact Java class. Its builder starts empty. [ExchangeTest](../../../lingua-bg-interchange/src/test/java/eu/ideya/lingua/bg/interchange/ExchangeTest.java) uses a test-only newline codec. It omits an unterminated final line and does not check malformed UTF-8. Retain it as a contract fixture and test the production handlers independently.

## Goals / Non-Goals

Keep ordered field values intact across a write and read cycle. Source bytes can differ because the writers choose LF endings and a single CSV quoting convention. Keep raw resources available separately when byte identity matters. Defer linguistic judgments, header selection, schema validation and automatic dialect detection. Preserve existing Core lemma ordering, UIDs and persistence by keeping the formats independent of Core.

## Decisions

### Typed built-ins with explicit opt-in

Add `TextFormats` in the existing exported package with public `ResourceFormat<String> TEXT` and `ResourceFormat<DelimitedRow> CSV` and `TSV` constants. Offer `TextFormats.registry()` for defaults and `TextFormats.registry(TextFormatOptions)` for custom settings. Build immutable snapshots using the existing builder. The CLI uses the default factory. Applications can copy individual handlers into a custom builder. Prepopulating every builder would take identifiers away from existing client registrations.

Use a public `DelimitedRow(List<String> fields)` record with a defensive immutable copy. Reject an empty list and nulls at construction. An empty field is a legitimate value. A map would discard duplicate names and require a header decision. Plain text needs only a string.

A Java application can use the existing visitor directly.

```java
var formats = TextFormats.registry();
var reader = formats.reader(TextFormats.TSV).orElseThrow();
source.visit(options, (where, payload) ->
    reader.read(payload, row -> consume(where, row)));
```

Here `source`, `options` and `consume` belong to the caller. The application chooses a suitable member before parsing. The reader receives only bytes. The closure preserves the location without putting source paths into every row.

### Preserve exact UTF-8 by default

Use immutable `TextFormatOptions` carrying `stripInitialBom`, `maxRecordBytes` and `maxFields`. Use the [specified defaults](specs/text-and-delimited-formats/spec.md) and reject nonpositive bounds before I/O. Only readers use the marker flag. Retention gives a lossless default for an initial U+FEFF. A CSV source with a byte order mark immediately before an opening quote needs stripping enabled. In that mode probe the initial bytes only while they match the marker and replay any mismatch. An input consisting solely of a stripped marker yields zero records.

Use UTF-8 decoders and encoders configured to report invalid input. Keep all state local to each invocation, including the first-byte flag, counters and buffers. Reusing the same reader across members must also work after a previous failure. No caller-owned stream is closed or retained. The API requires sequential processing and makes no new concurrency guarantees.

### Parse a small, explicit grammar

Use an internal byte scanner with bounded buffers and a strict JDK UTF-8 decoder for completed field content. ASCII delimiters cannot split a valid multibyte character. This lets the reader count original bytes, recognize boundaries even across chunks and attribute errors to the correct logical record. Decode before handing the complete row to the callback. Count terminators inside quoted CSV as content. Outside quotes, emit on CR and suppress one immediately following LF. A final separator ends the current record without creating a phantom record at EOF.

Apply the following states for CSV. Line-oriented text and TSV share the boundary handling and bypass quoting entirely.

| State | Action |
| --- | --- |
| Field start | A quote opens a quoted field. A comma completes an empty field. Any other data starts an unquoted field. |
| Unquoted | Append data until a comma or record end. Fail on a quote. |
| Quoted | Append all bytes including line breaks until a quote. Fail on EOF. |
| After quote | A second quote appends one quote and resumes quoted input. Accept comma, record end or EOF. Reject anything else. |

Keep a separate flag for a started record so a trailing comma at EOF retains the last empty field. Never collect the entire stream or request another record after callback failure.

I considered Apache Commons CSV. The locally available 1.14.1 source in `Lexer.parseSimpleToken` accepts a quote within an unquoted token and `parseEncapsulatedToken` permits whitespace after a closing quote. Enforcing the proposed grammar and byte limits around that parser would duplicate much of the scanning work. Keep this release JDK-only for record processing and revisit library support if dialects expand.

### Bound both directions and preserve errors

Apply the byte limit before growing the raw field buffer, including syntactic quotes and delimiters in the counter. Check field capacity before starting another field. The independent field limit bounds rows containing many empty values. Test with reduced limits and with a stream that never finishes a quoted record. Container expansion budgets continue to cover the whole traversal.

Encode one record at a time into a bounded buffer. Check representability and field counts, use strict incremental encoding and include escape expansion in the output limit. Write that record and LF before advancing the single-use iterator. Finish codec buffers without flushing or closing the caller's stream. Format validation can fail before any bytes of that row are written. A downstream I/O failure may leave partial output.

Report codec failures through a public `RecordFormatException` extending `IOException` with format ID, one-based logical record number and a stable reason category for encoding, syntax, unrepresentable values or limits. Avoid raw values in messages. Keep caller and underlying I/O exceptions intact. Source context remains available to the visitor.

## Risks / Trade-offs

- **Some resources use quoted TSV or permissive CSV.** Document the literal TSV and strict CSV examples. Introduce separate profiles later if verified sources need them.
- **A custom scanner needs edge-case coverage.** Test every state at EOF, split multibyte sequences and delimiters, and compare exact input and output examples alongside generated round trips.
- **The default bounds can reject unusually large rows.** Explain how Java callers can raise limits for a known source and keep the defaults independent of container selection.
- **CLI discovery can imply a conversion command exists.** Keep help precise about Java handlers and retain rejection of unsupported commands.

## Migration Plan

Ship the API, packaged registration, CLI tests and launch examples together. Callers with custom registries keep their existing construction code. Update scripts that expect empty discovery output to use the [three registered identifiers](specs/resource-interchange/spec.md). Before release, rollback can restore empty CLI registration and remove the new handlers, tests and documentation together. Existing dictionaries and archives require no migration.
