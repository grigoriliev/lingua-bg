# Proposal

## Why

Curators need to know how much vocabulary another distribution adds and how much apparent agreement comes from normalization or shared ancestry. Audit profiles each input separately (P1) and makes directional decisions for marked keys (A4), leaving even two entirely unmarked inventories without an overlap measure.

## What Changes

- Add an Audit Java API and an `inventory` command for one pinned local collection of Bulgarian text, Hunspell dictionaries, TSV and XML. Compare supplied form and lemma spellings separately.
- Count all eligible spellings under exact and Core stress-normalized rules. Report set sizes, intersection, union, contributions from each side and exact Jaccard fractions. Explain incomparable pairs and undefined ratios.
- Repeat comparisons across declared upstream families. Show what each input adds in collection order and preserve each credit even when a mirror adds nothing.
- Report collisions involving stress, whitespace, case, mixed scripts and word boundaries. Offer authorized original examples separately from aggregate counts. Keep collection-wide memory and output limits.
- Cover the roadmap archives, mirrors and later editions with synthetic fixtures and packaged examples.

## Capabilities

### New Capabilities

- `lexical-inventory-comparison` covers reviewed source and family overlap, attribution, diagnostics and the corresponding public results.

### Modified Capabilities

## Impact

Java 25 clients gain types in Audit's existing export. CLI callers gain a leading subcommand with versioned JSON. No existing command, review schema, comparison format, dependency or Java target changes. No known breaking changes or unresolved compatibility questions.

Reuse Audit admission, observations and feature projections, Core spelling analysis and Interchange readers. Exclude direct files, new codecs, disk-backed grouping, record links, redistribution, generated forms and lexeme or sense alignment. Dictionary IDs, persistence and ordering remain untouched.
