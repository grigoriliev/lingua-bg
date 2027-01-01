# Design

## Context

See [proposal.md](proposal.md) for the study question. Commit 0814296 introduced directional stress comparison. Its Vocabulary groups all eligible words but Comparison decides only marked origins. Commit cc53e93 added projected observations. Commit aaaa609 added P1, whose FeatureCounts discards exact spelling sets after each input and counts nonblank forms even when stress classification excludes them. Neither public summary can reconstruct the intersection.

ReviewBindings currently enforces one role across a comparison side. StressCounts trims before notifying its observer and returns early for phrases and most other exclusions. SourceFamily.sharesFamily explicitly treats `unknown` as unresolved.

## Goals / Non-Goals

- Decode each selection once and compare the same eligible population under both rules. Preserve the exact spelling as supplied by the decoder.
- Separate study choices about role and family from parser behavior. Let users audit what changed under normalization without treating a potential collision as a vocabulary match.
- Keep existing A3, A4 and P1 callers independent of inventory storage, permissions and limits. No common public observation model or migration of existing results.

## Decisions

### Add a separate Audit entry point

Expose `LexicalInventoryComparison.compare(collection, root)` with an overload for options (examples and limits), immutable result records and a checked failure with a safe code. Use only Audit and JDK types in the existing export. Dispatch `inventory` alongside `profile` before Commons CLI. Extending `compare` would overload its two sides, direction, role mapping and persistent bundles with a different unit of work.

Keep Audit and Interchange on Java 25 and Core production on 11. No dependency, JPMS descriptor, Interchange API or format changes. Membership uses strings and input IDs. It never allocates WordEntry IDs, touches UIDs, changes lemma order or serializes a dictionary.

### Bind every selection before lexical access

Factor common pin and identity validation from ReviewBindings. Add an inventory policy per input without weakening the one-role checks elsewhere. Use A4 selectors for one field, including TSV selections from a wider row. Use P1 strict full-width TSV or XML projections for multiple targets. This avoids imposing P1 width on A4 profiles. Ignore annotation values after authorized projection. Never pair form and lemma arrays by position.

Build one ScopeValidator request per input using the field sets in the delta. Examples use an explicit local RETAIN and TRACE request on compared fields only, with Evidence.NONE. They carry source-level attribution like private A4 TSV and have no record links. Aggregate keys are transient. Neither mode grants export. Keep the checked identity, family and obligations per input even for identical bytes.

Reuse ArtifactPass measurement across all inputs before traversal, stability checks around each visit and the final full recheck. Reload profiles against pins. Use WordInput for single targets and ProjectionEvidence SUMMARY for multi-target rows with the same completeness checks as FeatureRun. Preserve LIMIT through wrapped callback errors. Borrow caller collection streams, close CLI files and private sinks and release request-local state on every exit. No scratch files or shared mutable caches.

### Share classification before grouping

Extract a package-private candidate classification path from StressCounts. Supply P2 with the raw candidate, disposition and eligible Core analysis synchronously, including access to the original before early exclusions. Preserve A4 malformed review callbacks and A3 counters without retaining candidates in those callers. Share the A4 eligible comparison key operation. Reusing the whole Vocabulary would charge irrelevant stress vectors, lose outer whitespace and miss excluded candidates.

Maintain separate sets by input, role and rule. Track filtered headers once per input. For each role and diagnostic build a collection-wide map from diagnostic key to distinct variants. WHITESPACE compares raw variants with identical trimmed text. The other categories compare trimmed variants. Use Locale.ROOT for CASE and the fixed Latin-to-Cyrillic map a→а, e→е, o→о, p→р, c→с, x→х with uppercase equivalents for MIXED_SCRIPT. Apply each diagnostic independently to avoid compounded folds. Test BOUNDARY and MIXED_SCRIPT results with the shared classifier without recursively invoking diagnostics.

Only example mode retains supporting input sets for each original. Select representatives by original String order after grouping. Emit diagnostic categories in WHITESPACE, CASE, STRESS, BOUNDARY, MIXED_SCRIPT order, including zeros, with examples sorted by diagnostic key. An example contains two original strings and their respective source lists. A group can signal review even if both variants come from one source.

### Separate source contribution from family diversity

Use collection input IDs as source selection IDs. Each selection contributes its keys missing from the preceding union for that role and rule. Preserve this order dependence explicitly as `addedKeys`. Pairwise leftOnly and rightOnly remain independent of other sources. Unknown-family inputs participate in source comparisons and additions only. A known family counts once even if empty. A declared family count measures reviewed groupings and makes no statistical independence claim.

Union mapped member sets within each known family, preserving empty mapped roles. Reuse one unordered pair routine at both levels. Iterate the smaller set for membership checks, derive both differences and union with checked arithmetic, and keep an integer fraction to avoid rounding. A Cartesian product of occurrences would conflate duplicates with contributions.

### Bound both grouping and publication

Use configurable positive Java limits with CLI defaults of 1,000,000 distinct memberships, 32 MiB retained UTF-8 lexical text, 100,000 pair rows and 16 MiB encoded result including LF. Charge each inserted set entry, diagnostic bucket, variant and example support association, including family and running unions. Charge retained lexical strings per stored copy. Duplicate observations only increment checked counters. Pre-count pair rows by level, role and rule before materialization, including missing-role rows. Bound both modes using the same JSON encoder and a counting sink for Java. Fail on excess before publishing results.

Use fixed-field version 1 JSON in the order given by the delta. Input rows carry attribution, header and disposition counts, family introduction and per-role rule sizes and additions. Family rows carry family ID, member IDs and per-role rule sizes. Pair rows carry left, right, role, rule, reason and metrics, with null reason on defined comparisons. Jaccard holds numerator and denominator. Diagnostics carry role, category, group count and optional examples. Serialize fully before stdout, exclude volatile attempt IDs and never echo lexical data in errors. A failed output stream can still leave a prefix, so consumers must check exit status.

## Risks / Trade-offs

- Pair count grows quadratically → reject over-budget requests before building the matrix. Disk-backed work remains S1.
- Data budgets cannot guarantee a particular JVM heap → test repeated keys under constrained heap and distinct keys at limit boundaries.
- Script lookalikes and word boundaries are ambiguous → label these as diagnostics and publish the finite mapping. No transliteration or sense inference.
- Shared classification changes could affect existing consumers → compare existing fixture outputs byte for byte and run A3, A4 and P1 heap and packaged checks.

## Migration Plan

Ship the additive Audit API and command together with opt-in examples. Existing collections can be reused if their grants and profiles qualify. Roll back by reverting the Audit addition and shared refactor together. There is no persisted state to convert.
