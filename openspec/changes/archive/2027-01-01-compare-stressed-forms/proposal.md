# Proposal

## Why

A3 counts five marked occurrences in A and three in B, but a curator cannot tell which spellings are absent, lack stress or carry different marks. The two occurrences of `планина́` should support one missing key, while `въ́лна` against `вълна́` warrants review of the variants.

## What Changes

- Add an Audit Java operation and leading `compare` command for two independently selected local files or reviewed collections. Require Bulgarian language and compatible roles. Propose `form` and `lemma` with an explicit mapping across roles.
- Count all eligible keys and compare distinct marked position patterns directionally. Preserve multiplicities and distinguish absent, unmarked only, disjoint, partial and covered keys.
- Offer aggregate counts, deterministic JSON Lines findings with full evidence, or a missing-only TSV with one row per distinct stressed spelling. Check both sides for the requested use before reading artifacts.
- Bound in-memory grouping and evidence. Verify closed files before declaring success in a fresh run directory. Keep lexical content out of the separate Audit report.

## Capabilities

### New Capabilities

- `word-comparison` covers admission, grouping, review flags, directional decisions and limits.
- `audit-findings` covers Java and CLI delivery, traceability, privacy and publication.

### Modified Capabilities

None.

## Impact

Audit callers gain an additive API in the existing export. A3's streaming counts, M0 declarations, M1 verification, numeric AuditResult, registry and Turtle CLI retain their contracts. Existing processing-only reviews need separate approval for comparison. No known breaking changes, new dependencies or unresolved migration requirements.

Use existing Core analysis and Interchange readers and writers. Leave extraction reports unchanged. Exclude RDF selection, affix generation, dictionary and sense matching, correction, family analysis, Jaccard reporting, disk-backed grouping and redistribution.
