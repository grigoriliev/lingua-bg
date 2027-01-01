# Proposal

## Why

Curators can select archived forms and Core can analyze one spelling, but Audit cannot yet say how many eligible occurrences carry stress. [Roadmap A3](../../../ROADMAP.md#a3--add-archive-stress-audit) needs reproducible counts that preserve duplicate forms and explain exclusions.

## What Changes

- Offer an explicit Java operation and a leading `stress` command for one local input or a reviewed M1 collection. Recheck permissions, mappings and whole artifacts within each collection run.
- Stream selected UTF-8 lines and Hunspell dictionary words. Require Bulgarian letters, allow attached combining marks and internal hyphens, and account separately for layout, headers, phrases and other exclusions.
- Use `BulgarianStress.analyze` to count marked occurrences once, flag multiple positions, and exclude standalone grave i and malformed occurrences. Report the exact fraction or undefined for zero eligible forms. Publish totals only after complete success.
- Require Core privately in Audit's descriptor and exercise both launch paths with synthetic fixtures.

## Capabilities

### New Capabilities

- `word-observations` covers direct and reviewed selection, decoding, eligibility and bounded delivery.
- `stress-coverage` defines occurrence accounting, failure handling and the Java and CLI summaries.

### Modified Capabilities

- `maven-reactor-build` extends Audit regression checks to stress counting with the matching Core and Interchange modules.

## Impact

A1 captured the Turtle behavior, M1 already supplied both Maven dependencies and A2 exported the analyzer in Core (commits 4dfec09, 25d369a and 921cda4). Refresh older Core snapshots and runtime paths. The new leading command reserves `stress`. Existing option-first invocations, source commands, verification bundles and Java signatures stay compatible. No unresolved migration is known for documented callers.

Only Audit code, its tests, documentation and the build contract change. Keep Java 11 Core, Java 25 Audit and Interchange, and existing exports. Exclude distinct spelling comparisons (A4), findings, affix generation, RDF observations (R3), general profile projections, new evidence files and dictionary changes.
