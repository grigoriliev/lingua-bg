# Proposal

## Why

Hunspell resources distribute lexical entries and affix rules in separate files. The current text reader exposes their lines, but a curator would have to write a parser to distinguish words, flags, morphology, class headers and rules. Preserving these distinctions lets later linguistic analysis trace each observation back to its source.

## What Changes

- Add independent `hunspell-dic` and `hunspell-aff` UTF-8 formats with typed Java readers, iterable writers and streaming writers. Preserve raw lines, spelling, homonyms, flag strings, aliases and rule order.
- Expose the approximate dictionary count as a header record for single-pass output. Distinguish prefix and suffix class headers from their counted rules and retain other affix directives, including unknown extensions.
- Support both formats in version 1 profiles and the existing `extract` command. Use one profile run per file role and project one JSON Lines object per entry or directive. Keep header and layout accounting in the existing provenance report.
- **BREAKING** The combined registry and packaged `formats` listing grow from six to eight identifiers. Help changes too. Consumers that compare exact text or assume six formats need an update.

## Capabilities

### New Capabilities

- `hunspell-interchange` defines dictionary and affix records, structural parsing, bounded UTF-8 handling, writing and diagnostics.

### Modified Capabilities

- `resource-interchange` adds both typed formats to discovery and documents the new CLI output.
- `resource-profiles` adds the reader options, path views and projection rules for both roles.
- `extraction-provenance` defines per-line accounting, filtered layout records and configuration identity for both codecs.

## Impact

The baseline includes the local [CoNLL-U change](../archive/2026-12-30-add-conllu-support/proposal.md) and its six-format registry. [BuiltInFormats](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/BuiltInFormats.java) registers format families. [ResourceProfiles](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceProfiles.java) already projects a structured record through JSON paths. Extend these contracts without changing the existing signatures, exports, dependencies, profile schema, report schema or commands.

Follow the [Hunspell file format manual](https://manpages.debian.org/testing/libhunspell-dev/hunspell.5.en.html) for the supported structural subset. Limit this change to Interchange on JDK 21. Exclude personal dictionaries, legacy charset conversion, automatic pairing, flag or alias resolution, spell checking, inflection generation, Core import and RDF generation. Verification uses synthetic fixtures.
