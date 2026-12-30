# Design

## Context

The baseline is `c7a937c`. [BuiltInFormats](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/BuiltInFormats.java) combines six formats. [Extraction](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/Extraction.java) resolves one typed reader and one streaming writer per run. [ResourceProfiles](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceProfiles.java) can already map an ordered object to JSON Lines with a separate report. See the [proposal](proposal.md#why) for motivation.

## Goals / Non-Goals

Preserve what the resource actually declares, including distinct entries with the same spelling and repeated directives. Support reproducible, separate extractions and line-preserving Java transfers. A successful parse establishes the [structural contract](specs/hunspell-interchange/spec.md) only. It cannot certify that a flag has a corresponding class, that a word is a lemma, or that a rule licenses a particular form.

## Decisions

### 1. Register two explicit formats

Expose `HunspellFormats.DIC` and `HunspellFormats.AFF` typed to `HunspellDicRecord` and `HunspellAffRecord` in the existing exported package. Provide default and configured Hunspell-only factories and register both keys in both combined factory overloads. Keep identifiers sorted as specified in [discovery](specs/resource-interchange/spec.md). Preserve all existing family registries, Java signatures, the JDK 21 target and JPMS exports. No new library or native spell-checking engine is required.

A paired reader would need policies for missing files, duplicate archive names, correlated fingerprints and mismatched releases. Separate roles fit the existing one-source contract. Never guess a role from a filename or look up a companion. For a mixed archive, use exact member selections in two profiles. An empty selector still sends every leaf to the selected reader. The general affix grammar can accept unrelated text, so selection matters.

### 2. Make each physical line a typed value

Use immutable variants with a mandatory raw line and typed accessors. Avoid maps keyed by spelling or flag because collisions would discard evidence. Expose factories for callers constructing new records, including a dictionary count, entries and explicit affix headers and rules. Derive fields from the supplied line or validate them against it. Reject mismatches before serialization. Provide a structured dictionary entry factory that escapes literal slashes and separates any morphology with a tab. Check that parsing the result recovers the requested values.

| Role | Variants | Profile output |
| --- | --- | --- |
| Dictionary | Count, entry, blank | One object per entry |
| Affix | Blank, comment, directive, class header, rule | One object per directive, including headers and rules |

The [Hunspell manual](https://manpages.debian.org/testing/libhunspell-dev/hunspell.5.en.html) describes an approximate dictionary count, multiple flag encodings and affix classes. Apply the following extraction policies.

- The first dictionary line is always a typed count. Later all-digit lines are words. Scan for the first tab or space-delimited two-letter morphology tag before splitting flags, so slashes inside annotation values stay intact. Retain all other spaces in a word. Recognize a literal leading slash, consume each backslash-slash pair as a literal slash in the word, and keep unrelated backslashes. A flag string is opaque even if it looks numeric. A tab is the unambiguous separator for a morphology alias. A phrase containing a tag-like token is inherently ambiguous. Retain `raw` for review.
- In an affix file, use spaces and tabs as token separators. Keep the original argument tail after its leading separators. A missing argument tail is null. A full-line comment is layout. Keep inline hashes in the arguments. Unknown directives and alias tables, including `AF` and `AM`, remain ordered ordinary directives. Record a `FLAG` declaration without interpreting any other line through it.
- Track only the active class direction, exact flag and remaining rule count. At a class boundary parse the four header tokens. Allow a trailing hash comment after the count, preserving it in the raw line and arguments. During a class, parse the first four rule tokens, then the optional condition and remaining morphology. Preserve continuation flags inside the add token. Store literal `0` and `.` unchanged. The remaining counter disambiguates a four-token rule from a header. An unfinished class fails at the next expected line. Never compile conditions, allocate by declared counts or require a complete table in memory.

### 3. Stream within the existing byte and ownership contract

Use `TextFormatOptions.maxRecordBytes` and reader-only `stripInitialBom`. Ignore `maxFields` and JSON settings. Share one bounded byte scanner between the two roles. The general text reader accepts bare CR and has different marker behavior, so directly wrapping it would lose the required framing checks. Reuse [RecordBudget](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordBudget.java) for line numbers and byte limits, including comments and blanks. Charge each byte before buffer growth and decode strictly. Require explicit opt-in to discard one leading marker per payload. Reject any remaining initial marker. A non-UTF-8 `SET` fails even if the declaration itself is ASCII. A standalone dictionary cannot inherit a companion's encoding. Document this UTF-8 restriction.

Supply a fresh parser per read and a fresh [RecordSession](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordSession.java) per writer. All state belongs to one operation. Use the same structural checks in both directions. Bound and strictly encode a raw line in [Utf8RecordBuffer](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/Utf8RecordBuffer.java) before publishing it and the uncharged LF. Propagate caller failures unchanged. Never flush or close borrowed streams. Leave already accepted lines visible on late errors. A failed write may leave partial bytes.

An explicit count record lets a dictionary writer emit the first line immediately, even for a non-seekable destination. A synthesized exact count would require replay, seeking or a spool. Preserve the caller's estimate. A count-only output such as `0` followed by LF is valid. Finishing an empty dictionary session fails. Closing an abandoned session emits nothing. One dictionary session represents one dictionary. An identity transfer of multiple dictionary members would encounter a second count and fail. Use separate sessions for separate files or an explicit caller transform that supplies a single count. Profile output always uses a single JSON Lines session and handles each member's header independently.

### 4. Project only data records and preserve lineage

Extend [ResourceProfile](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceProfile.java) with the two format IDs, the existing text byte and BOM options, and the existing path grammar. Route typed values through `ResourceProfiles.run`. Return normally without emitting for layout and count records. For data, construct the [specified ordered view](specs/resource-profiles/spec.md) once with `JsonValue.NullValue.INSTANCE` for absent fields, then reuse the existing path projection. Unknown keys fail as usual. This preserves the distinction between absent morphology and an invalid selector. Full projections repeat raw and parsed content, so they may exceed the independent JSON Lines writer budget.

[ExtractionReport.codec](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ExtractionReport.java) already includes the applicable text settings and restricts `maxFields` to CSV and TSV. Verify this with fixtures and keep its existing serialization when it matches the [provenance delta](specs/extraction-provenance/spec.md). The dictionary count is part of the codec grammar. It never sets the profile's delimited `header` option. Only the raw input fingerprint covers the whole original file. Use resource labels to describe a common release when known. Neither labels nor matching archive hashes establish that two members belong together.

### 5. Exercise two independent runs

For a synthetic `demo.zip`, let `bg.dic` contain the following lines.

```text
2
книга/A st:книга po:N
книга
```

Let `bg.aff` contain the following lines.

```text
SET UTF-8
# Synthetic example
SFX A Y 1
SFX A а и а is:pl
```

Use these version 1 profiles as `entries.json` and `rules.json`, respectively.

```json
{
  "schemaVersion": 1, "id": "bg-entries", "version": "1",
  "resource": {"id": "demo", "release": "v1"},
  "container": {"members": ["bg.dic"]},
  "input": {"format": "hunspell-dic"},
  "fields": [{"target": "entry", "path": []}]
}
```

```json
{
  "schemaVersion": 1, "id": "bg-rules", "version": "1",
  "resource": {"id": "demo", "release": "v1"},
  "container": {"members": ["bg.aff"]},
  "input": {"format": "hunspell-aff"},
  "fields": [{"target": "kind", "path": ["kind"]}, {"target": "source", "path": ["raw"]}]
}
```

Pass each argument list separately to the packaged Interchange launcher with fresh destinations.

```text
extract --profile entries.json --input demo.zip --output entries.jsonl --report entries-report.jsonl
extract --profile rules.json --input demo.zip --output rules.jsonl --report rules-report.jsonl
```

Expected `entries.jsonl` has two lines. Both retain the same spelling.

```jsonl
{"entry":{"raw":"книга/A st:книга po:N","word":"книга","flags":"A","morphology":"st:книга po:N"}}
{"entry":{"raw":"книга","word":"книга","flags":null,"morphology":null}}
```

Expected `rules.jsonl` has three lines.

```jsonl
{"kind":"directive","source":"SET UTF-8"}
{"kind":"class","source":"SFX A Y 1"}
{"kind":"rule","source":"SFX A а и а is:pl"}
```

The expected dictionary totals are three decoded and completed, one filtered and two accepted. The affix totals are four decoded and completed, one filtered and three accepted. With `--records`, dictionary input 1 and affix input 2 each have zero output. No generated forms appear.

## Risks / Trade-offs

- [Dialect and encoding variation] → Document the accepted subset, preserve original files and raw text, and fail on incompatible explicit encodings. Unmarked input that happens to decode as UTF-8 cannot be independently verified.
- [Partial results] → Enforce outstanding rule counts on normal read completion and writer finish. Preserve existing CLI staging, exclusive publication and report retention. Java callers must check both destinations before consuming results.
- [Sensitive annotations] → Full projections expose raw text. Choose narrower paths if necessary and keep report detail opt-in.
- [Exact discovery consumers] → Document the two new identifiers, test sorted output on both launch paths and preserve all previous lookups.

## Migration Plan

1. Introduce codecs and tests in Interchange, then enable combined discovery and profile dispatch. No persisted Core dictionary, UID layout, lemma ordering or Audit changes are needed.
2. Update help snapshots, scripts and examples together. Keep existing profiles, reports and configuration digests compatible.
3. To roll back, stop Hunspell runs and restore the earlier Interchange build and discovery expectations. Retain the original inputs, profiles and reports for replay with a supporting build.
