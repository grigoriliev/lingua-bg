# Proposal

## Why

The current TSV reader treats every physical row as a record. CoNLL-U extraction needs a sentence boundary so that comments, word annotations, multiword tokens and empty nodes stay together across archive traversal, transformation and provenance reporting.

## What Changes

- Add `conllu` as a typed Java reader, iterable writer and streaming writer for the ten-column [Universal Dependencies v2 format](https://universaldependencies.org/format.html). Preserve all column strings, original identifiers, comment order and Unicode spelling.
- Bound work per sentence, check structure before delivery, and write deterministic UTF-8 output with LF sentence separators. Document accepted input variations and the limits of structural validation.
- Accept `conllu` in version 1 resource profiles through Java and the existing `extract` command. Apply `path` selectors to an ordered sentence object with `comments` and `rows`. Emit one JSON Lines object per sentence.
- Use sentence positions in the existing provenance report and include only effective CoNLL-U codec settings in its configuration.
- **BREAKING** The combined registry and packaged `formats` command gain a sixth entry, `conllu read,write`, before `csv`. Help changes too. Consumers that assume five identifiers or compare exact output must update.

## Capabilities

### New Capabilities

- `conllu-interchange` defines sentence values, structural checks, bounded UTF-8 reading, streaming output and diagnostics.

### Modified Capabilities

- `resource-interchange` extends typed discovery, CLI help and the ordered format listing.
- `resource-profiles` adds sentence projection to the closed reader and selector grammar.
- `extraction-provenance` specifies sentence accounting and configuration identity for CoNLL-U.

## Impact

At `e05251b`, [BuiltInFormats](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/BuiltInFormats.java) combines two format families, [ResourceProfiles](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceProfiles.java) dispatches five identifiers, and [ExtractionReport](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ExtractionReport.java) includes row settings for every non-JSON format except plain text. All three need coordinated changes. Preserve existing API signatures, report and profile versions, old configuration digests and CLI grammar. Older binaries cannot run a profile naming the new format.

The change stays in Interchange on JDK 21 with the existing exports and dependencies. Core and Audit remain independent. Exclude CoNLL-U Plus, other CoNLL dialects, full UD validation, per-word output, automatic normalization, dictionary import and RDF generation. Use synthetic fixtures only.
