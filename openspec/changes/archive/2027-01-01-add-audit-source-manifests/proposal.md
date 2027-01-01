# Proposal

## Why

Audit checks a review against a declared source, but a different local file can still be supplied under that declaration. M1 lets curators verify complete artifacts before use and reproduce the same payload selection from a relocated checkout without a network connection.

## What Changes

- Add a versioned, ordered Audit collection for either side of an audit. Bind each relative file to an exact M0 identity, a pinned review declaration and a separate pinned Interchange profile for its mapping and member selection.
- Add a Java API and `source verify` command. Check all requested uses before artifact access, stream SHA-256 over every original file before traversal, then inventory selected payloads without projecting records.
- Record tool, runtime, configuration, policy and input evidence per attempt. Verify closed inventory and report files before declaring completion. Fail privately on any refusal, drift or incomplete result.
- **BREAKING** for standalone Audit builds and hand-built runtime paths. Install matching Interchange alongside Core and regenerate the runtime path. Move this prerequisite forward from A3 to reuse bounded traversal.

## Capabilities

### New Capabilities

- `audit-sources` covers local collection binding, verification, offline selection and replay evidence.

### Modified Capabilities

- `maven-reactor-build` covers both Audit prerequisites in selected, full and standalone builds while preserving independent Interchange and Core builds.

## Impact

Commit `fed6c73` added declaration inspection and request checks. Neither SourceCommand nor ScopeValidator reads referenced bytes. ResourceSource.visit already handles nested selectors and duplicate entries. Audit will use it privately on JDK 25. Preserve M0 schema, grants, lemma inventory, inspection output, legacy Turtle behavior, Interchange profiles and reports, and Core's Java 11 contracts. Verify combined Jena and RDF4J runtime resolution and logging on both launch paths.

Exclude remote acquisition, review authentication, lexical projection, A3 counts, R3 parsing, comparisons and publication. A successful inventory attests only to the checked attempt. It grants no future use of a path.
