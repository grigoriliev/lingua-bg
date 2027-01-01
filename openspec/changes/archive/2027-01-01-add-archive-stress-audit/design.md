# Design

## Context

`LinguaBGAudit` dispatches a leading `source` before Commons CLI. Otherwise its default list is the entire registry and its runner handles RDF models. `SourceVerification` checks whole files around a selection-only traversal. Its receipts cover one inventory attempt. `ReviewBindings` already validates pinned profiles and reads their private settings from the validated JSON. Core's exported `BulgarianStress` preserves valid positions even alongside malformed accents.

## Goals / Non-Goals

Keep both paths on the same form classifier and require complete success before returning counts. Preserve M0 restrictions without collecting a corpus or recording word positions. Keep the observation internal until another consumer needs it. See [proposal](proposal.md) for exclusions.

## Decisions

### Separate command and typed result

Dispatch leading `stress` before the option parser alongside `source`. Adding an entry to DefaultAuditRegistry would also change legacy lookup and tie file traversal to the RDF model loop. Keep the original registry, help and version intact. Use the exact grammar and output order in [stress-coverage](specs/stress-coverage/spec.md). Serialize a completed summary once as compact UTF-8 JSON with explicit null and LF. Keep the fraction exact even for large counts.

Expose `StressCoverage.count(Path input, Format format, List<String> members)` and `StressCoverage.count(SourceCollection collection, Path root)` in the exported Audit package. Nest Format (TEXT, HUNSPELL_DIC), immutable Summary with long accessors matching the counter names, and Fraction with long numerator and denominator. Return Optional<Fraction> from coverage(). Snapshot the member chain and reject invalid arguments before I/O. Use a checked StressException with code() for operational errors. The CLI loads collections through SourceCollection.load and closes the stream. Java callers retain ownership of any stream passed to that loader.

Add ordinary `requires eu.ideya.lingua.bg.core` to Audit. Its Maven compile dependency already exists. Keep Core and Interchange types out of public signatures to avoid transitive JPMS requirements. No new packages exported or POM dependencies. Keep Audit and Interchange at 25 and Core at 11.

### Two ways to establish inputs

Direct calls assert local Bulgarian form input for standalone use, including synthetic tests. Use LocalFiles.regular, automatic container recognition, default limits and typed reader defaults. This path supplies no study authorization. Never fall back to it after a collection error.

For a reviewed run, reuse M1 checks within the call. Factor shared metadata validation in ReviewBindings so source verification keeps its own request and A3 supplies a separate request. Validate each pinned profile with ResourceProfile.load before reading the same bounded JSON with private Gson. Enforce [word-observations](specs/word-observations/spec.md), including exact bg/form and selector checks. Preserve pinned outer mode, members, limits, stripInitialBom and maxRecordBytes. Reload against pins as needed instead of keeping all profiles. Exposing new Interchange settings or running profiles through JSON Lines would enlarge the contract or lose layout counts.

Request PROCESS and TRANSFORM on form with Evidence.NONE and Destination.MEMORY. Treat the local console as an aggregate display. No lexical fields leave the process. Do not retain, trace, compare or export field values. Publish no record evidence or new M1 bundle. A lemma-only M1 example remains valid for verification and requires a separately reviewed form fixture for A3.

After all grants, measure every original artifact with ArtifactPass before any decoding. Check stability around each visit, repeat whole-file measurements and check the original stamps again before returning. Calling source verify first would add another traversal and persist a different operation's evidence. Its prior success cannot cover a later read.

### One synchronous pass

Use ResourceSource.visit once per input with an exact member chain. Empty chains in Interchange select everything. Reject any callback with more archive steps than names before reading it, and reject zero callbacks. Preserve distinct input and layer ordinals within the current callback only. Compression adds no archive step. Use one fresh read per payload via TextFormats.TEXT or HunspellFormats.DIC. The visitor borrows the stream and traversal owns cleanup. Do not stop early after a match.

Route count and blank records directly to counters. Feed each line or Entry.word() through the ordered rules in word-observations. Use the Unicode White_Space property, including NBSP. Keep the decoded original and trimmed candidate separate. Call BulgarianStress.analyze once per single token. Check isStandaloneGraveI() and malformedMarks() before accepting any positions(). For shape, scan comparisonSpelling() by code point against the letters `абвгдежзийклмнопрстуфхцчшщъьюя` and their capitals, Unicode mark categories and U+002D. Require a letter after each hyphen and allow marks only on letters. No vowel minimum or dictionary lookup. This is a spelling filter and makes no linguistic correctness claim.

Pass one transient observation (bg, form, original, analysis and permitted input context) to compatible counters synchronously. Keep record totals and mutually exclusive dispositions plus the overlapping multiple count. Derive eligible and coverage from totals. Use checked long arithmetic and fail on overflow. Avoid vocabulary sets, record logs and shared mutable state. No WordEntry allocation, UID changes, lemma reordering or serialization impact.

### Completion and failures

Discard counters on any failure. Preserve M0 and M1 codes, map direct file checks to INPUT_IO, RecordFormatException to RECORD_FAILED and remaining traversal failures to SELECTION_FAILED. Keep errors free of causes, suppressed details and paths. Convert failures after cleanup. Independent calls have separate grants, readers and counters.

## Risks / Trade-offs

- Stable-file checks cost extra sequential reads and cannot detect every transient replacement. Require a stationary trusted collection throughout.
- An unusually long form can expand during normalization. Preserve finite reader and container bounds and test many distinct moderate records under a constrained heap. Embedded ZIP buffers have their own capacity.
- A strict alphabet excludes some historical forms and punctuation. Report other separately and document the exact policy with the example totals.

## Migration Plan

Install matching Core and Interchange before standalone Audit verification and regenerate runtime paths. Existing M1, Turtle and dictionary formats require no conversion. Roll back by restoring the prior Audit JAR and matching runtime path. New clients using StressCoverage need the new Audit version.
