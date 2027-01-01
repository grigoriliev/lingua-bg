# Design

## Context

M0 deliberately trusts declarations. SourceManifest.load borrows its stream and ScopeValidator.check returns a request-specific authorization. The shipped example digests are placeholders. ResourceProfile.load validates a mapping but keeps its settings package-private. ResourceSource.visit reopens a path and drains selected payloads. Extraction.run would also decode records and can emit record evidence. M1 needs only the traversal.

## Goals / Non-Goals

**Goals**

- Make a trusted collection and stable local tree sufficient to reproduce an ordered inventory. Keep memory independent of artifact size and payload count.
- Separate permission, observed byte identity, selected occurrences and completion so a caller can tell which checks passed.

**Non-Goals**

- No signed attestations, Git operations, downloads, hostile concurrent filesystem protection, raw payload API, lexical reader or permanent grant. A3 and R3 must repeat checks within their own operations.

## Decisions

### One collection per side

Publish `source/collection-v1.schema.json` (Draft 2020-12). Use a closed object with integer `schemaVersion: 1`, `id`, `revision` (immutable checkout ID or release label), `toolRevision` (researcher's build revision) and `inputs`. Reuse M0 strict JSON limits, Unicode checks and identifier rules. Treat revisions as declarations. Reject floating selectors in documentation and never resolve them. Use this entry shape, with angle brackets standing for real lowercase SHA-256 values.

```json
{
  "id": "dictionary",
  "artifact": "files/bg.zip",
  "source": {
    "id": "demo", "release": "2", "distribution": "zip",
    "layer": "lexicon", "artifactSha256": "<whole file>"
  },
  "manifest": {"path": "reviews/bg.json", "sha256": "<declaration bytes>"},
  "profile": {"path": "profiles/bg.json", "sha256": "<profile bytes>"},
  "language": "bg", "fields": ["lemma"], "encoding": "UTF-8"
}
```

Fields are distinct nonempty M0 tokens in profile target order. Require at least one. Use the source tuple plus the declaration's actual layer status for identity comparison, then check resolution separately. Pin exact declaration bytes to preserve family, review, licence, credit and notices even across reviews of the same identity. Never merge by file, digest or family. A collection ID and input ID identify an entry within a pinned collection revision. No filesystem order, side-specific schema or embedded changes to either v1 format.

### Preflight without opening artifacts

Expose immutable Audit types in the existing package. Proposed Java surface is `SourceCollection.load(InputStream)`, `SourceVerification.verify(SourceCollection, Path root, Path run)` returning a receipt, and `SourceVerification.check(Path run)` for local bundle validation. Retain the hash of the borrowed declaration bytes. Use typed failures with a safe code and attempt ID for verification. Keep all mutable state per call. Close owned files even on failure. No third-party or Interchange types cross the boundary.

Require a trusted, stationary local root, metadata and output parent. Check slash-separated relative components lexically before access. Reject schemes, drives, control characters, empty components, dot segments and backslashes. Walk without following links and require regular files. Reject path collisions between control files and artifacts. Treat metadata as trusted separate inputs, never recursively scan a checkout. Apply artifact filesystem checks only after all metadata passes. Require a fresh direct child of an existing output parent outside the input tree.

For each entry in order, read each metadata file once into bounded bytes, check its pin and pass those same bytes to the existing loader. Map invalid metadata or conflicting profile labels to BINDING_MISMATCH. Require profile resource ID and release to match, compare optional rightsRef with the review reference, and treat sourceRef only as an opaque label. Require exact field targets. Researchers remain responsible for truthful selector semantics and declaring all inputs to later transformations.

Use the validated JSON to read only needed metadata with private Gson, including container options with ContainerOptions.DEFAULT for omissions. Cross-check default and explicit options against Interchange in tests. This avoids reflection, duplicating full profile validation or adding public Interchange getters. Use the raw profile SHA-256, explicitly distinct from extraction's projection digest. For bounded retention, discard large metadata after each check and reload against pins if needed. Keep only the bounded collection, compact per-entry facts and the current profile in memory.

Use ScopeValidator.check with exact identity, language and mapped fields for PROCESS and TRACE, Evidence.NONE and a persistent local destination (implies RETAIN). Record no positions within lexical data. Archive entry ordinals distinguish selected payloads at the source level. No export or redistribution. Propagate M0 refusals unchanged. If a necessary use is denied, stop without a destination. Do not infer extra operations from a mapping or allow future use of an inventory as authorization.

### Verify first, then select

After admission reserve the run directory exclusively. For each artifact stream SHA-256 through a fixed buffer over the complete original bytes and compare with SourceIdentity.artifactSha256. Check size, file key where available and modification time around reads. Reject I/O as INPUT_IO and observed drift as DIGEST_MISMATCH. Finish every digest before visiting the first file. A checksum on selected members alone misses changes elsewhere in a ZIP.

Use ResourceSource.visit once per input with its pinned container settings. Enforce existing per-input bounds including skipped entries. Count each matching leaf and let traversal drain bytes. Reject empty selections. Translate traversal failures to SELECTION_FAILED without causes. Check attributes and repeat full digests after traversal before completion. Avoid copying raw artifacts to scratch, which could retain forbidden data. Multiple passes cost I/O and cannot exclude a transient change restored between checks. Require stable snapshots throughout. No reusable verified path or callback escapes.

### Evidence and completion

Write compact UTF-8 JSON Lines with LF, schemaVersion 1 and fixed key order. Publish field layouts and golden vectors with the Audit guide.

- `inventory.jsonl` contains one row per selected leaf with collection ID and revision, input ID, artifact SHA-256 and outermost-first layer kinds and one-based archive positions (zero for compression, empty chain for plain). Omit run IDs, paths and names. The pinned collection and profile resolve each occurrence back to its mapping.
- `report.jsonl` uses a fresh UUID and consecutive sequence numbers on every event. Start with collection hash, revision, tool revision, runtime vendor/version, launch mode, logical command without paths, software hashes and verification policy version. Fingerprint actual packaged tool and runtime JARs in launch order using SHA-256 and ordinals without path labels. For exploded test launches label unpackaged code explicitly and never scan classpath directories. Never present these as JARs.
- Emit per-input settings with identity, declaration pin as the rights reference, profile ID/version/hash, UTF-8, scope and policy versions, requested fields and uses. Compute Audit configuration SHA-256 over compact ordered JSON of verification version, profile hash, effective outer mode, exact members, depth, entry and byte limits, encoding, declaration pin, language, fields, uses, evidence and destination flags. Use UTF-8, no LF, decimal integers, literal non-ASCII and standard JSON escaping. Publish only its hash for sensitive settings. Add measured sizes and digests only after verification. End with success and inventory count, size and digest or a safe failure code when writable.
- Compute hashes and sizes while writing. Close inventory, independently reread it, then finish and close the report and reread it. Check framing, event order, totals, identities and both byte fingerprints. Exclusively write `complete.json` last with version, attempt ID, collection hash, counts and both file sizes and digests. Check the closed receipt and bundle before returning success. Treat missing, corrupt or inconsistent evidence as incomplete. A detached receipt avoids circular hashing. It detects accidental corruption, without authenticating a replaced bundle.

On failure preserve a safe failed report where possible, clean up only files owned by this attempt, and invalidate any receipt. Never rely on cleanup for validity. If reporting or close fails, return OUTPUT_IO without a success claim. Preflight failures return a code directly with no disk writes. Keep diagnostics free of paths, raw exception messages, causes, suppressed exceptions and record evidence.

### Launch and build compatibility

Branch only on the exact leading `source verify` pair before the old SourceCommand argument check. Keep old usage bytes for other verbs. Use the existing local argument rules and UTF-8 output. Map collection file access to INPUT_IO. The new usage is `Usage: lingua-bg-audit source verify --collection FILE --root DIR --run DIR` plus LF.

Add a matching Audit Maven dependency and non-transitive JPMS requires on Interchange. Reuse traversal instead of maintaining an archive decoder. Leave Core's Maven edge, JPMS use of Simplicity, Java 11 target, UIDs, lemma order and persistence untouched. Both consumers of Java 25 codecs stay on JDK 25. No Interchange API or format changes.

## Risks / Trade-offs

- Broader runtime graph → inspect Maven mediation, automatic module names, split packages and SLF4J providers with Jena and Rio together. Preserve legacy CLI channels on both launch paths.
- Names or record order in error chains → whitelist evidence, inject late failures and inspect every sink, including partial files.
- Mutable inputs and untrusted pins → document stable local storage and independent review of the collection and receipt. Hashing alone cannot establish provenance or rights.

## Migration Plan

Install Core and Interchange before standalone Audit verification and regenerate runtime paths. Introduce the opt-in command and examples with real synthetic pins. Keep M0 inspection examples unchanged. Roll back by reverting Audit additions and its new dependency together, retaining bundles for offline inspection. Never fall back to unscoped execution.
