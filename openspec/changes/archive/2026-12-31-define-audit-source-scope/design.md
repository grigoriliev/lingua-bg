# Design

## Context

The [roadmap](../../../ROADMAP.md#m-reproduce-an-audit-from-a-repository-or-release) separates scope from acquisition and replay. Today `ResourceProfiles` sends selected records in encounter order to JSON Lines and copies declared rights references to a report. Even summary mode leaves data ordered. Record mode also reveals positions and input/output links. Filtering after extraction would already have written prohibited evidence.

Audit currently dispatches only RDF audits. Its Java 25 module exports one package. The packaged legacy CLI rejects `--manifest`. A1 supplies the test harness and compatibility baseline. M0 planning is independent, but implement against A1 before adding commands.

## Goals / Non-Goals

Make a reviewed policy executable for one source and one layer. Keep a field's applicable review available to future consumers without tying it to a lexical entry ID. Enforce decisions within Audit-controlled execution. Researcher-supplied identity, mappings, language labels and decisions are trusted inputs. The API cannot constrain unrelated Java code or establish that a declaration is true.

No source acquisition, digest verification against actual files, parser for linguistic data, collection runner, join, study publication or canonical assertion model. No record reports in M0. No automatic application to existing unscoped RDF or extraction calls.

## Decisions

### One declaration per reviewed layer

Ship a JSON Schema (Draft 2020-12) and examples with Audit. For example, the digest below stands for synthetic bytes. Its presence says nothing about whether a file has been acquired or checked.

```json
{
  "schemaVersion": 1,
  "source": {
    "id": "demo-001",
    "name": "Bulgarian Example Dictionary",
    "release": "1.0",
    "distribution": "demo-tsv",
    "artifactSha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
    "family": "demo-dictionary",
    "layer": "lexical-annotations",
    "layerStatus": "resolved",
    "ancestry": "unknown",
    "derivations": []
  },
  "rights": {
    "license": "CC-BY-4.0",
    "reviewReference": "demo-review-001",
    "status": "reviewed",
    "credit": "Synthetic example",
    "notices": []
  },
  "permissions": {
    "process": true,
    "transform": true,
    "retain": true,
    "compare": true,
    "trace": true,
    "export": true,
    "redistribute": false
  },
  "scope": {
    "language": "bg",
    "allowedFields": ["lemma", "upos", "features"],
    "operationFields": {
      "retain": ["lemma"],
      "compare": ["lemma"],
      "trace": ["lemma"],
      "export": ["lemma"]
    },
    "retainRecordOrder": false,
    "retainRecordIdentifiers": false,
    "retainSourcePositions": false
  }
}
```

- Require the shown structure except for individual permission decisions, `operationFields` and its entries, licence and review reference. Omitted booleans in `permissions` are unresolved. Evidence flags are mandatory. Reject nulls, coercion and duplicate array entries. Use nonempty unique field lists. Each operation list can only narrow `allowedFields`. Absent lists use that ceiling **only** for explicitly permitted operations.
- Use exact case-sensitive ASCII tokens matching `[A-Za-z0-9][A-Za-z0-9._-]{0,127}` for IDs, release, method, field and language labels. No wildcard or inferred language equivalence. Name, licence, credit, review reference and notices are nonblank Unicode strings without control characters. Keep them out of diagnostics. Treat a missing or blank review reference as unresolved for inspection. Use exactly 64 lowercase hex characters for the whole artifact SHA-256.
- Use `resolved|unresolved` for layer status and `reviewed|unresolved` for rights status. Family is a token or the reserved value `unknown`, which never groups unrelated sources. Ancestry is `original` or `unknown` with no links, or `derived` with one or more distinct links. Each link carries parent `id`, `release`, `distribution`, `layer`, `method` and `certainty` (`confirmed|uncertain`). Reject direct self-links. Do not fetch parents, infer their permissions or require complete ancestry for an independently reviewed layer.
- Keep the digest separate from the resource/release/distribution/layer tuple. A single digest key would collapse releases. Embedding this contract in an Interchange profile would couple linguistic permissions to a codec and change an established format.

### Loader and Java boundary

Expose immutable `SourceManifest`, `SourceIdentity`, `SourceFamily`, `SourceDerivation`, `SourceLayer`, `UsagePolicy`, `ScopeValidator` and `ScopeViolation` in the existing Audit export. Copy nested collections defensively. Apply the same invariants to Java construction and JSON loading. A valid declaration can describe a blocked use. Keep structural errors distinct from negative decisions.

Provide `SourceManifest.load(InputStream)` over a bounded borrowed stream. Use strict UTF-8 decoding, validate surrogate pairs and detect duplicate names before mapping. Pin Gson 2.15.0 directly with private `requires com.google.gson` for streaming tokens. It is already present transitively in the current Audit runtime. Avoid reliance on Jena's dependency graph, reflective binding or a new Audit-to-Interchange edge. Keep schema and parser aligned with shared conformance fixtures, including byte-level cases outside JSON Schema. Do not expose Gson types or open packages. Core stays on Java 11 and Audit and tests on 25.

### Check the whole request before execution

Have `ScopeValidator` evaluate an immutable request with identity, layer, language, operations, required fields per use, evidence and intended sinks. Return a decision with bounded violation codes or a scope bound to that exact request and manifest. Prevent caller fabrication of authorized results. Carry per-field source identity, policy version (v1), review reference, obligations and effective restrictions in the trusted decision. A future derived assertion can retain separate support from each source. Never combine grants by union or automatically transfer a parent's grant.

1. Check identity and layer, review, then processing. Fail closed even if flags conflict with the review. Return `SOURCE_MISMATCH`, `LAYER_UNRESOLVED`, `REVIEW_REQUIRED`, `PERMISSION_UNRESOLVED` or `PERMISSION_DENIED` as applicable.
2. Reading maps to `process`. Require `transform` for projection, `compare` for comparison, `retain` for persistent results or scratch, `trace` for provenance, `export` for outgoing data and additionally `redistribute` for sharing. Derive required uses from the operation and sink, including retention for saved exports. A local comparison in memory does not imply sharing. Require a channel for credit and all notices on export or return `OBLIGATIONS_UNMET`.
3. Check language and every required field against all applicable limits, including inputs to a derived value. Reject with `LANGUAGE_FORBIDDEN` or `FIELD_FORBIDDEN`. Ignore unrequested fields. Block unavailable evidence with `EVIDENCE_FORBIDDEN`. Require all three evidence flags and trace permission for record-level linkage, including surrogate links. Source-level trace alone can identify a release. Reject any execution mode unable to honor the approved scope.
4. Provide a small executable path for unordered lemma inventories. Accept lazy candidates exposing language before field access. Only fetch the approved lemma for matching records. A mismatched request fails preflight, while nonmatching individual candidates are skipped without reading lexical values. Return a distinct set in deterministic lexical order after success. No encounter-order emission, per-record callbacks to output sinks, positional hashes or scratch files. Use an explicit distinct-lemma limit and fail with `LIMIT` before exceeding it. Do not offer general unrestricted writers or pass raw rows to clients.

Keep mutable state local to one invocation. Close Audit-owned resources, leave borrowed inputs open and discard partial results on failure. Convert processing errors at the boundary to `EXECUTION_FAILED` without retaining causes, suppressed exceptions, user values, paths or stack traces in diagnostics. Test with sentinel inputs and permutations, checking writes as they occur as well as final files. A cleanup-only strategy would expose forbidden data before deletion.

### Command compatibility

Dispatch only when the first token is exactly `source`. Parse the complete grammar before opening anything. Require one verb, literal `--manifest` and one local path. Reject extra options, stdin and URLs. Own and close that file. Keep existing help/version and RDF dispatch unchanged outside this namespace. Use fixed UTF-8 lines terminated by LF. Send usage errors to stderr with status 2. Use status 1 for `MANIFEST_IO`, `INVALID_MANIFEST`, `UNSUPPORTED_VERSION` or validation refusal. Never echo bad arguments or parser exceptions.

`validate` checks structure and baseline processing eligibility only. `explain` describes even blocked policies and never runs an audit. Print only validated tokens and fixed labels, sort fields lexically and list uses in the order below. Use RESTRICTED for a narrower field or evidence scope, PROHIBITED for explicit denial and UNRESOLVED for absent decisions. A blocked prerequisite overrides dependent grants. Include a final reason line for a blocked baseline. Example for the declaration above follows.

```text
Source demo-001
Release 1.0
Layer lexical-annotations
Language bg
Process PERMITTED features lemma upos
Transform PERMITTED features lemma upos
Retain RESTRICTED lemma
Compare RESTRICTED lemma
Trace RESTRICTED lemma
Export RESTRICTED lemma
Redistribute PROHIBITED
Excluded record-order record-identifiers source-positions
```

## Risks / Trade-offs

- A manifest could claim approval it lacks → document the trust boundary and separate researcher review from M1 file binding. Use synthetic fixtures only.
- An eager input adapter could expose sentence context before selection → require lazy field access or refuse the adapter. Test with forbidden getters that fail if called.
- Different permissions on one field across releases → keep decisions per request, including in concurrent calls. No shared cache keyed by digest or family.
- New command collisions → document the reserved leading token and rerun A1 on both launch paths. No change to Interchange registration, CLI, guide or report schema.

## Migration Plan

Introduce schema, Java checks and tests before exposing inspection commands. Document that existing calls have no study policy enforcement. Require M1 to bind actual inputs to reviewed identities before any real study use. Roll back by removing the new command branch, API and direct dependency together. Preserve declarations for review and never fall back to unscoped execution.
