# Design

## Context

The reviewed stress and comparison paths introduced in ed068ef and 0814296 share ReviewBindings, ArtifactPass and StressCounts. ReviewBindings validates a full profile, then formFormat accepts only text and dictionary input. StressCounts derives trace positions from its disposition count. ComparisonWriter always emits null subrecord. Those assumptions work for one candidate per source record.

ResourceProfiles.run already filters TSV headers per payload and writes one JSON object per XML record, including arrays with zero or many strings. ExtractionRun accepts data synchronously before sending its corresponding record event. An empty container member list in Interchange visits every leaf, while Audit requires an exact name at each archive boundary.

## Goals / Non-Goals

**Goals**

Keep a single classifier and policy check for both consumers. Bound transient projection state per input, preserve each supported occurrence and release results only after every source and sink check succeeds.

**Non-Goals**

Leave the public direct format enum, commands, module descriptors and on-disk schemas unchanged. Audit and Interchange stay on Java 25 with the existing private dependency. Core stays on Java 11. No dictionary allocation, UID changes, lemma ordering or serialization changes. No intermediate files or public observation API.

## Decisions

### Select a private input strategy after review

Generalize the internal input used by StressCoverage and ComparisonInputs.Selection. Keep StressInput for text and Hunspell, including dictionary layout. Add a profile-backed alternative for TSV and XML. Extending the public enum would also expose direct formats without selectors.

Validate each pinned profile and inspect the same bytes for the supported selector and sole target. Reuse the existing role and scope checks including both sides before measurement. Reject additional projected targets even when allowed by a manifest. Unselected source columns remain outside the projection. Reload against the pin for each visit and preserve the separate VERIFY path.

Measure all artifacts first. For empty member lists inspect with the pinned options and reject a chain ending in zip or tar before projection. For named selections rely on exact Interchange matching. Require a selected payload, even when it contains zero selected XML records. Keep before/after stability checks and final full-file checks. Inspection and fingerprinting add reads but do not decode a second set of records.

### Consume one live projection per artifact

Run the validated profile through ResourceProfiles.run. This keeps XML namespace and mixed-content handling, TSV header state, codec bounds and transform identity with their owner. Reimplementing selectors in Audit would require tracking changes to those contracts independently.

Audit owns two separate synchronous in-memory OutputStreams. Frame strict UTF-8 by LF across arbitrary write boundaries, cap each line at its Interchange writer bound, and reject partial trailing frames. Count and hash exact data bytes including LF. Validate the single expected target and scalar or array shape. Use fresh state for each run. Close both sinks on every path and discard partial counts on failure. Never accumulate an entire stream.

- For stress, aggregate and TSV findings choose SUMMARY. Classify data as it arrives. Require filtered to equal payloads for headered TSV and zero otherwise. Add payload and header totals once from the verified summary. No positions, record events or per-row evidence are needed.
- Only JSON Lines findings with RECORD_LINKS use RECORDS. Track the current anonymous layer vector, payload and local input cursor. Hold at most one projected object pending its record event. Require the first header event per headered payload to have null firstOutput and count zero with no pending object. Every other event must claim exactly the next output, starting at one per extraction across payloads. Reset local input numbering at payload boundaries. Reject missing, extra or out-of-order frames, including a pending object at a boundary. Count headers and payloads once.

In both modes check version, mode, run ID, event order and sequence, source fingerprint against ArtifactPass, start configuration and terminal success against the returned ExtractionSummary. Require decoded = completed = filtered + accepted and accepted = complete data lines. Verify byte count and SHA-256 independently. In RECORDS also reconcile event counts. Never publish either stream. Use checked arithmetic and release results only after run return, both closes and all rechecks.

### Keep source positions independent of coverage

Feed each selected string through StressCounts unchanged. A TSV header contributes one disposition. XML contributes the length of its array, so an unmatched selection adds zero and an empty selected element adds one layout. This preserves the existing summary equation. Counting an XML entry once would break that equation for repeated forms.

For traced candidates pass explicit coordinates through the observer and Comparison.Link. Translate anonymous extraction layers to existing uppercase kinds and compressor position zero. Supply the original input ordinal and local record, then null for TSV or the one-based XML array index before exclusions. Charge existing comparison budgets for every retained candidate and link, including malformed reviews. Preserve the scalar path and deterministic ordering.

### Bind the effective configuration

Keep the existing ComparisonReport hash algorithm for old formats. For projected inputs retain the successful extraction configSha256 per input. Hash compact UTF-8 JSON without LF using the current ordered policy prefix, then role, format (TSV or XML), extractionConfigSha256, then the existing limits in order. Interchange includes the transform and reader settings in that digest. The separate profileSha256 still binds exact bytes. This avoids deriving XML settings from TextFormatOptions or publishing selector text.

## Risks / Trade-offs

- Cross-stream timing can change → test the actual writer order and fragmented frames. Reject inconsistent lineage with RECORD_FAILED without buffering an unbounded queue.
- Projection may exceed a writer bound even for valid input → document this limit. Map codec, mapping and reconciliation errors to RECORD_FAILED, traversal failures to SELECTION_FAILED, detected source drift to DIGEST_MISMATCH and Audit budget or counter overflow to LIMIT. Preserve existing review, file and publication codes. Sanitize failures including cleanup exceptions.
- Extra fingerprint passes cost I/O → retain independent collection verification and exercise generated inputs with a constrained heap. Only comparison retains vocabulary under its existing limits.
- A downstream reader may assume subrecord is always null → document the XML case with an exact example and verify existing fixtures byte for byte.

## Migration Plan

Ship the Audit JAR with the matching reactor dependencies. Curators opt in by pinning a supported profile and matching review and collection fields. Existing collections need no migration. Rolling back restores the previous BINDING_MISMATCH for these new mappings. Keep prior bundles and pins intact.
