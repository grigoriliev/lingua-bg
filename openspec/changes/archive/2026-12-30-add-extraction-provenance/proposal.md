# Proposal

## Why

Interchange can stream a selection of archive members into one output, but the output alone cannot identify which occurrence of a repeated member produced a row or whether a later error invalidated the run. Callers need an auditable record of input identity, processing settings, record lineage and completion that leaves the data format intact.

## What Changes

- Add an opt-in Java extraction runner for one stable local source, one reader, a synchronous per-record transform and one streaming writer. Reuse the current container, pipeline and JSON Lines APIs.
- Write a separate versioned JSON Lines report with declared resource and release references, effective configuration, SHA-256 digests, selected payloads, counters and a terminal success or failure event.
- Offer summary reporting and explicit record-level tracing. Record-level events link each decoded input to its contiguous range of accepted outputs, including zero-output filters and one-to-many transforms.
- Keep raw values, source paths, archive names and free-form exception messages out of reports. Preserve the existing first-failure and borrowed-stream contracts. A missing or damaged terminal event leaves the report incomplete.

## Capabilities

### New Capabilities

- `extraction-provenance` defines the extraction boundary, report format, source and output identity, trace semantics, diagnostics and failure handling.

### Modified Capabilities

None. The existing pipeline, codec, registry, container and command contracts remain unchanged.

## Impact

At `91f7ffe`, [ResourceLocation](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceLocation.java) carries archive positions, [RecordPipeline](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordPipeline.java) owns session completion and [JsonRecordWriter](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/JsonRecordWriter.java) can delay output until finish. The runner must distinguish an accepted record from finalized bytes. Existing users keep their current calls and incur no reporting cost. Opt-in users supply a separate destination and incur a sequential source fingerprint pass.

The proposal adds no dependency, CLI command or JPMS export. It excludes acquisition, rights decisions, automatic provenance inference, reusable resource profiles, cross-record joins, continuation after invalid input, publication and changes to Core or Audit. A report documents one operation. It grants no permission to use or release data.
