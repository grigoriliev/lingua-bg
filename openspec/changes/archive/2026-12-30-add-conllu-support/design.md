# Design

## Context

See [the proposal](proposal.md#why) for the scope. At `e05251b`, a [TextRecordReader](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/TextRecordReader.java) reports a logical line or delimited row at a time. Its TSV mode treats comments and empty lines as rows. Passing this directly to a profile would give a single sentence many unrelated input positions. [ResourceProfiles](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceProfiles.java) already dispatches one typed reader per run, projects JSON values by path and emits one JSON Lines object per successful data record.

## Goals / Non-Goals

Preserve the sentence as the smallest independently transferable unit. A successful read, write and reread should give equal sentence values, including the same annotation strings and IDs. Keep all operations local, bounded and independent of Core or a particular treebank. Leave linguistic interpretation, per-word expansion, metadata indexing, graph validation and lexical identity to later work.

## Decisions

### 1. Represent one annotated sentence explicitly

Add `ConlluFormats.CONLLU` as a `ResourceFormat<ConlluSentence>` in the existing exported package. Offer default and configured CoNLL-U-only registries and register the same handlers in both combined factory overloads. Keep the existing text, JSON and custom factories isolated. No new JPMS export, dependency or Java target is needed.

Use immutable Java 21 records for the sentence and its rows. Copy the ordered lists of comment strings and rows, reject nulls, and keep the ten named row components as strings. Expose a row kind derived from the ID with word, multiword token and empty node alternatives. Check ID spelling before deriving the kind. Check relationships across rows in one shared sentence validator used on read and write. An invalid ID constructed in Java can be rejected immediately with a content-free argument error. Validate the remaining representability constraints at the writer boundary for sentence-numbered errors.

A generic list of TSV cells loses the meaning of the ID and makes accidental reordering easy. A numeric ID loses the distinction between `1.1` and `1.10`. A map of metadata would collapse repeated comments. Keep FEATS, DEPS and MISC opaque, including their original separator order and literal underscores.

### 2. Use a documented structural subset of UD v2

The [UD v2 specification](https://universaldependencies.org/format.html) defines the row kinds and canonical file conventions. The [CoNLL-U Plus extension](https://universaldependencies.org/ext-format.html) permits other layouts. The proposed [codec contract](specs/conllu-interchange/spec.md) deliberately separates data preservation from treebank certification.

| Concern | Decision |
| --- | --- |
| Input framing | Accept LF or CRLF and EOF after a final row. Skip extra empty separators. Reject bare CR, comment-only sentences, mid-sentence comments and whitespace-only rows. |
| Unicode | Decode strictly. Retain even non-NFC input to preserve original stress marks. Strip a single initial BOM only on request. Output never adds one. |
| Layout | Recognize comments at column one. Reject the reserved `global.columns` assignment after the hash, allowing horizontal spacing around the key and equals sign. Split rows on literal tabs, preserving empty cells for validation. |
| Identifiers | Start a new word counter per sentence. Check the next word, current empty-node suffix, pending range start and final covered word. Compare integer components independently. Reject overflow without parsing huge arbitrary-precision numbers. |
| Cross-row checks | Require a pending range to be followed by its first word. Disallow a new range until the prior span ends. Allow empty nodes between covered words. At sentence end check every range endpoint and forward HEAD reference against the final word count. |
| Annotation scope | Apply row-specific restrictions and preserve partially annotated words. Skip graph connectivity, root counts, cycles, enhanced-edge parsing, controlled vocabularies, feature sorting and required treebank metadata. |

The writer uses LF and one blank line per sentence. This gives predictable framing while retaining the original code points, so arbitrary input bytes can change on a round trip. Retain the source separately whenever exact bytes matter.

### 3. Bound the reader and writer at the same boundary

Use `TextFormatOptions.maxRecordBytes` and the input-only `stripInitialBom` that [ExtractionRequest.Codec](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ExtractionRequest.java) already carries. The format has fixed width. Ignore `maxFields` and all JSON options for this codec. A separate options component on the public codec record would change its constructor and record shape for two existing knobs.

Implement a byte scanner with strict per-line decoding. Charge content as it arrives, including every tab. Hold the preceding terminator width until another nonempty line starts. Charge that width only for internal line breaks. Thus `# x\r\n` before a row consumes five bytes, and the final row terminator and separator cost zero. Check the default 8 MiB budget or supplied limit before growing buffers. Independently cap the number of nonempty lines at 65536 to bound object overhead from many short comments or rows. This fixed format ceiling is independent of traversal limits. Avoid unbounded line reads or splitting an entire payload.

Validate at the empty separator or EOF and deliver immediately, resetting counters and comments after each sentence. New reader state belongs to one payload. A failure before delivery produces no partial record. Keep sentence state local to the call so parallel visits using the same registry or profile cannot interfere.

Implement the writer as a `StreamingResourceWriter` using [RecordSession](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordSession.java) and its iterable bridge. Check the sentence, stage its UTF-8 bytes within the budget using a reporting encoder, and write the complete framed sentence on acceptance. No trailer is needed. A stream error can leave partial bytes. Reuse existing terminal state, suppression and borrowed stream rules. Distinguish invalid encoding, structural input, unrepresentable output and limits through the established reason codes.

### 4. Reuse version 1 profiles and provenance

Extend [ResourceProfile](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceProfile.java) with the closed `conllu` option set. Use its existing `path` validation. On each reader callback build the [ordered sentence view](specs/resource-profiles/spec.md) once, then use the existing JSON projection logic. Reuse immutable values for repeated paths. This avoids a separate field language, and exposes the row sequence without choosing which rows are linguistically relevant. A writer limit still applies to the expanded JSON object. No CLI switches or alternative output mode are needed.

Share the existing `ResourceProfiles.run` → `Extraction.runVisits` route. The reader alone handles comments and separators, so neither counts as a filter. Each delivered sentence enters the transform once. One Java output session spans the selected payloads. In [ExtractionReport.codec](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ExtractionReport.java) restrict `maxFields` to CSV and TSV. Keep the configuration field order from the [report delta](specs/extraction-provenance/spec.md). An identical path projection on JSON and CoNLL-U can share a projection digest while the reader format distinguishes their configuration digests. Preserve summary privacy and caller opt-in for positions.

### 5. Exercise the boundary with a synthetic Bulgarian example

Use these two lines followed by one empty line as `demo.conllu`. The data row contains nine literal tabs.

```text
# sent_id = demo-1
1	Чета	чета	VERB	_	Person=1	0	root	_	_

```

Save the following profile as `profile.json`.

```json
{
  "schemaVersion": 1,
  "id": "bg-sentences",
  "version": "1",
  "resource": {"id": "synthetic"},
  "input": {"format": "conllu"},
  "fields": [{"target": "sentence", "path": []}]
}
```

Pass these arguments to the packaged Interchange launcher with fresh destinations.

```text
extract --profile profile.json --input demo.conllu --output data.jsonl --report report.jsonl
```

Expected data is one line ending in LF.

```json
{"sentence":{"comments":["# sent_id = demo-1"],"rows":[{"ID":"1","FORM":"Чета","LEMMA":"чета","UPOS":"VERB","XPOS":"_","FEATS":"Person=1","HEAD":"0","DEPREL":"root","DEPS":"_","MISC":"_"}]}}
```

Expect one payload, one decoded and completed input, zero filters and one accepted output. The report excludes the sentence content. Replacing the path with `["rows",0,"LEMMA"]` would select the first row's literal lemma. In another sentence the first row could be a multiword token with lemma `_`.

## Risks / Trade-offs

- [Compatibility] → Exact CLI comparisons and fixed format counts will change. Publish the new listing and assert all prior typed lookups and old configuration digests.
- [Structurally valid but linguistically incomplete input] → Document the validation boundary and retain raw annotations for downstream review.
- [Expansion and privacy] → Enforce output limits independently. A full sentence projection includes potentially sensitive comments and text. Select narrower paths when appropriate and keep report detail opt-in.
- [Large corpora] → Verify bounded memory across many sentences and fail early on excessive single-sentence size. Profiles can lower the byte limit. The line ceiling applies even with a larger Java byte budget.

## Migration Plan

1. Introduce the sentence API and codecs alongside the existing families. Check discovery and configuration compatibility before enabling the profile dispatch.
2. Update the CLI listing, examples and downstream format checks together. Verify the Java and CLI paths against synthetic plain and archived input. Leave existing profile files unchanged.
3. For rollback, stop runs using `conllu` profiles and restore the previous Interchange artifact and discovery expectations. Preserve source files, generated data and reports. Older binaries cannot replay CoNLL-U profiles.
