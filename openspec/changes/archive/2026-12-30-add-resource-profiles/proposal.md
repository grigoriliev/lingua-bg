# Proposal

## Why

Interchange can select an archive member, decode records and report an extraction, but a caller still writes Java for each column layout. A versioned profile would let a curator repeat an extraction with a reviewed field list and identify the mapping used in the existing provenance report.

## What Changes

- Define a closed UTF-8 JSON profile for one local source, exact member selection, built-in reader settings and an ordered projection into JSON Lines objects.
- Support literal text, named or positional CSV and TSV columns, and explicit paths into JSON and JSON Lines records. Resolve headers separately for every selected payload.
- Add a reusable Java profile loader and runner. Keep input and destination paths and permission to retain record-level traces under caller control.
- Add `extract --profile PROFILE --input INPUT --output DATA --report REPORT` using the same Java implementation. Preserve the five-format listing. Help and usage text change.
- Bind profile identity, revision and effective mapping to the existing version 1 extraction report without copying the profile or its selectors into that report.

## Capabilities

### New Capabilities

- `resource-profiles` defines profile validation, mapping rules, Java execution and the local extraction command.

### Modified Capabilities

- `extraction-provenance` defines the profile-specific declaration and accounting rules within the existing report schema.
- `resource-interchange` extends CLI discovery and usage with profile-driven extraction.

## Impact

The baseline is `91f7ffe` plus the local extraction-provenance implementation and specification. [Extraction.run](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/Extraction.java) accepts one transform for the whole operation. [ExtractionRun](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ExtractionRun.java) knows when a payload starts. The implementation needs a private hook there to reset header state while preserving the existing public transform API. Reconcile this dependency with the provenance changes before implementation.

Existing Java clients, codecs, report consumers and container commands retain their contracts. Scripts comparing exact help or usage text need an update. No additional runtime dependencies, exported packages or changes to Core or Audit are planned.

Version 1 excludes arbitrary scripts, remote access, user-defined plugins, joins, value normalization, inferred mappings, linguistic identity decisions and RDF generation. Resource labels carry caller declarations only. Use synthetic profiles and fixtures for verification.
