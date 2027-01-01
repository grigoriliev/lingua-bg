# Proposal

## Why

Curators need to know which Bulgarian sources supply comparable evidence before planning a retrieval study. Audit can count stress on one selected field, but that count cannot distinguish two analyses of one spelling or tell whether pronunciation, senses or frequency were measured.

## What Changes

- Add aggregate profiling of one reviewed local collection through Audit Java and `profile --collection FILE --root DIR`. Report each input separately.
- Use pinned version 1 TSV columns and XML text selections to count analyses, entries, lemma and form occurrences and distinct exact form spellings. Keep unidentified units explicit.
- Measure supplied POS and source tags, stress marks, pronunciation and notation, syllabification, senses, translations, identifiers and frequency with scale. Distinguish missing, unverified, conflicting, inapplicable and unmeasured evidence.
- Reject unsupported mappings and extra TSV columns. On fatal reads report safe extraction progress with an unknown remainder and withhold lexical results.
- Defer JSON and CoNLL-U adapters until a reviewed layer needs them, as outlined in ROADMAP.md. Exclude direct files, cross-source comparison, inferred annotations, canonical identities, record exports and acquisition.

## Capabilities

### New Capabilities

- `lexical-feature-coverage` — reviewed multi-field observations, feature denominators, aggregate results and failure accounting.

### Modified Capabilities

## Impact

Commit `cc53e93` added reviewed TSV and XML projection for single-target stress and comparison. ReviewBindings and ProjectionRun enforce that restriction. The profiler needs a separate admission policy and accumulator while sharing source checks and extraction accounting.

This is additive for Audit Java 25 callers and CLI users. It requires no new dependencies, JPMS exports, Core changes, Interchange behavior changes or schema migrations. Existing profiles remain valid for their existing uses. Strict width and target rules apply only to profiling. No known breaking changes or unresolved compatibility decisions.
