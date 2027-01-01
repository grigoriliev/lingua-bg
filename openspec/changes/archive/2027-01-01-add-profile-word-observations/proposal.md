# Proposal

## Why

Curators can already project a TSV column or repeated XML text with Interchange, but Audit rejects those pinned mappings for stress coverage and comparison. Accepting them directly keeps the original files, reviews and record positions together without requiring a separately reviewed text export.

## What Changes

- Extend reviewed `stress` and `compare` inputs to one TSV column or one XML `texts` selection. Keep the existing Bulgarian language, single target, role and authorization rules.
- Count a filtered TSV header once and each selected XML string independently. Preserve duplicate occurrences. Separate the number of classified observations from the number of Interchange outputs.
- Reconcile projected JSON Lines with extraction totals. For authorized traced findings, reconcile record ranges and distinguish repeated XML values with the existing nullable subrecord field.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `word-observations` — admit reviewed projections and check extraction accounting.
- `stress-coverage` — define the summary unit for repeated selections and filtered headers.
- `word-comparison` — accept reviewed projections on either side under existing role and evidence rules.
- `audit-findings` — specify projected occurrence links and bind effective profile settings to the report.

## Impact

Audit Java callers of `StressCoverage.count` and `StressComparison` and the corresponding collection commands gain input choices. Existing successful requests, signatures, schemas and direct formats stay compatible. Consumers of new XML findings must handle positive subrecord values. No known breaking changes or unresolved compatibility decisions.

The work affects Audit admission, observation delivery, comparisons, tests and documentation. No new dependencies, Core or Interchange changes, direct TSV/XML flags, JSON inputs, multi-field analyses, POS statistics or new command. The broader P1 feature inventory remains separate.
