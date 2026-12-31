# Proposal

## Why

A file digest identifies bytes, while a researcher reviews use of a particular release, distribution and layer. Audit currently has no way to enforce that distinction, and Interchange's optional `rightsRef` cannot prevent an ordered projection or a positional record report.

## What Changes

- Define a closed version 1 JSON manifest and publish its JSON Schema, synthetic examples and developer documentation. Describe one local distribution, artifact and selected layer, including family, multiple or uncertain derivations, review, credit and notices.
- Expose an immutable Java model, strict loader and operation-specific validator in Audit. Check language, fields, evidence and intended destinations before use. Preserve the source and policy behind each permitted field for future assertion-level decisions.
- Enforce restrictions in a scoped projection path. Test unordered lemma-only processing, including late failures and attempts to retain record links, without acquiring study data.
- Add `source validate --manifest FILE` and `source explain --manifest FILE` to the Audit launcher. Both inspect local declarations only. Use the same decisions as Java.

## Capabilities

### New Capabilities

- `audit-source-scope` defines the single-source declaration, authorization checks, restricted evidence handling and inspection commands.

### Modified Capabilities

None. The existing RDF command, Interchange profiles and extraction reports retain their contracts.

## Impact

Researchers provide reviewed decisions. Audit enforces those declarations without interpreting licences, authenticating reviewers or granting rights. Java clients gain types in the existing export. Audit declares Gson directly and privately on Java 25. No new reactor edge or Core change. Use A1's test setup before integrating M0.

The new leading `source` command reserves a formerly positional token. The current parser rejects `--manifest` and may ignore positional arguments. Document that compatibility risk and keep option-first RDF calls, help and version intact. Existing unscoped calls remain outside the study workflow.

Exclude acquisition, real catalogue fixtures, file verification and collection replay (M1/M2), linguistic profiling, actual inventory comparison, publication and canonical lexical integration. This change checks requests for those uses without implementing those workflows.
