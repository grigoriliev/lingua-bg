# Design

## Context

See [proposal.md](proposal.md) for the motivation and [lexical-feature-coverage](specs/lexical-feature-coverage/spec.md) for the contract. The reviewed word path introduced in cc53e93 checks a single role and flattens XML text before counting. That loses the entry boundary needed for annotation coverage. Interchange already emits one JSON object per selected record and reports extraction totals even on many failures.

## Goals / Non-Goals

Keep one record boundary through classification and separate extraction progress from linguistic denominators. Give curators repeatable presence counts with explicit limits on interpretation. Keep observations private. Determining whether two sources describe the same lexeme or use compatible scales still requires review.

## Decisions

### Separate admission within Audit

Add a profiling use to ReviewBindings. Share declaration, exact identity, ordered field and profile checks. Branch before the single-role checks. Request PROCESS and TRANSFORM with Destination.MEMORY and Evidence.NONE. Exact deduplication within an input is a transient counting operation. No inventory survives or crosses inputs. Using the comparison path would request unrelated grants and collapse spellings by stress key.

Use the existing ArtifactPass sequence from StressCoverage, including control-file alias protection, fresh pin checks on profile reload, stability checks around visits and final remeasurement. Reject implicit archive selection as in ProjectedInput. Run ResourceProfiles.run once per input with its original settings. Audit closes files and both private ProjectionSink instances. The collection loader continues to borrow caller streams.

### Make strict TSV width verifiable

General version 1 projection ignores unselected cells. A four-target header profile must pin `"header":true,"maxFields":4` and name four different columns. The reader rejects a fifth cell and selection requires all four. Headerless indices use the same proof. Rewriting the profile internally would obscure the reviewed settings. A second parser would duplicate decoding and introduce disagreement. XML uses the reviewed record boundary as an entry declaration, including the root in document mode.

### Classify observations at their own units

Consume a typed TSV analysis or XML entry within each callback. Validate exact keys and value shapes. Treat each TSV value as a singleton and each XML texts array as independent. Count every nonblank form and lemma occurrence and every blank separately. An empty array contributes no occurrences. Feed every form string through StressCounts for its existing exclusions. Keep exact original spelling keys, including case, whitespace and stress, separate from that classification.

Measure annotation presence per parent record. For example, two forms and three senses give one entry with senses. Array order cannot establish which sense describes which form. Do not zip arrays, multiply counts, split TSV strings or substitute lemma for form. A field absent from the mapping yields null, whereas a mapped empty field contributes missing. No placeholder vocabulary is assumed. The literal 0 is supplied evidence.

Use one shared qualifier per record. Ignore blank labels. Compare only enough distinct strings to detect ambiguity. Missing base values take precedence and exclude the qualifier as inapplicable. For present bases check conflicts first, then absent qualifiers, then observed pairs. Multiple pronunciations can share a notation. Frequency is single-valued per parent. Sources with several valid scales need a narrower reviewed mapping. These are presence checks with no numerical conversion, phonetic validation or tag decoding. Stress coverage alone cannot establish retrieval comparability.

### Bound exact spelling counts

Keep a per-input set with exact equality. Charge UTF-8 bytes only on first insertion and check both limits before retaining the key. Cardinality bounds object overhead and the byte limit bounds retained text. Discard the set before the next input. Approximation could change the homograph count and disk spill would change authorization. Counters use checked long arithmetic. Space also includes bounded metadata, output aggregates per input, traversal buffers and one bounded projection at a time. All state belongs to one invocation.

### Separate progress from successful results

Reuse ProjectionSink framing and isolate common source, event sequence, configuration, digest and totals checks from ProjectionRun's single-target delivery. Preserve the existing RECORDS path and stress failure behavior. For profiling require SUMMARY. Validate start and run identity, source fingerprint, terminal status and nonnegative counters. On success check decoded = completed = filtered + accepted, one filtered row per enabled header, accepted = object count and matching byte count and SHA-256. Withhold summaries through cleanup and final checks.

For a valid failure event expose only the five counters for that extraction. Never manufacture progress from callbacks if reporting fails. A malformed record can fail before callback entry and a short row can reach transformation. Neither reveals the unread count. Preserve an Audit LIMIT from the accumulator across writer errors. Use SELECTION_FAILED for traversal and archive I/O, DIGEST_MISMATCH for source drift and RECORD_FAILED for codec, projection or reconciliation failures. Strip causes and suppressed details at the public boundary.

### Add Java and CLI entry points

Expose LexicalFeatureCoverage.profile with immutable nested results and a checked profiling exception carrying code and optional progress. Use only JDK and Audit types. Dispatch the leading profile token before legacy parsing and serialize in spec order with fixed reason keys. Use the stress exclusion order from the spec and only inapplicable for qualifier exclusions. Other measured features have an empty exclusion object. Use collection and input IDs to resolve pinned identity without printing paths or raw values. JSON errors allow progress without changing the existing stress command's code-only errors.

## Risks / Trade-offs

- A source may use different record semantics. Require the curator to verify the parent unit and qualifier scope before pinning selectors.
- Shared extraction checks could affect comparison links. Preserve tests for XML subrecords, TSV headers and digest reconciliation on both paths.
- High spelling diversity can exceed the exact counting limits. Fail explicitly and document the bounds. Keep large duplicate streams independent of row count.

## Migration Plan

Ship additive Audit classes and command on Java 25 with the existing exports and dependencies. Prepare new reviewed profiles for strict TSV width or additional fields. Preserve existing commands, collection and profile schemas and Interchange behavior. Core remains Java 11 with no dictionary construction, ID allocation, UID, lemma order or serialization changes. Rollback consists of using the previous Audit JAR and discontinuing the new command. There is no stored state to migrate.
