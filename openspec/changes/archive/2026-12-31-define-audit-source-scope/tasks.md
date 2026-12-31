# Tasks

## 1. Manifest and identity

- [x] 1.1 Start from A1's verified Audit test setup. Read JAVA_STYLE.md, select JDK 25 and install compatible Simplicity. Confirm `mvn -pl lingua-bg-audit -am clean verify` runs the legacy suite before changing the CLI.
- [x] 1.2 Publish the version 1 JSON Schema and synthetic reviewed, restricted, unresolved and invalid examples. Validate the structural fixtures against the schema and document each expected outcome in the Audit developer documentation.
- [x] 1.3 Add the immutable source, family, layer, derivation and policy model in the existing export. Test defensive copies, two releases sharing bytes, distinct reviews in one family, multiple parents, uncertain links and unknown ancestry.
- [x] 1.4 Declare Gson privately and implement the bounded loader and structural validator. Run schema parity and Java construction tests plus duplicate keys, wrong types, BOM, Unicode, limits at and over each bound, unsupported versions, trailing input and stream ownership on success and failure.
- [x] 1.5 Document the model, schema location, loader and trusted declarations. Compile and run a JDK 25 consumer using only the public Audit package. Check that the reviewed example exposes the declared digest, credit and notices.

## 2. Scope checks and restricted execution

- [x] 2.1 Implement per-operation decisions and safe violations. Table-test every grant, denial and missing decision, unresolved layer or rights, missing review, wrong identity, language and disallowed fields. Confirm processing alone cannot authorize comparison, retention, tracing, export or sharing.
- [x] 2.2 Bind permitted fields to identity, review, operations and obligations. Test that changing release or destination requires a fresh check and missing credit or notices blocks export before any write. Exercise concurrent decisions for the same bytes with different permissions.
- [x] 2.3 Implement guarded unordered lemma projection and the distinct-value bound. Use synthetic lazy inputs to prove denied requests open nothing, language exclusions never fetch values, forbidden getters are untouched, and permuting records gives identical results. Reject positional provenance and insufficient evidence before capture.
- [x] 2.4 Inject a late failure, a limit breach and a failure containing sensitive text. Inspect all captured writes, diagnostics, reports, scratch activity and returned errors for sentence, order, IDs, offsets and links. Confirm no partial inventory or success signal escapes and no record reporting can start.
- [x] 2.5 Add an executable Java example to Audit documentation. Run it on JDK 25 and check the permitted lemma set and refused positional request against the documented results. Explain review obligations, unscoped legacy calls and M1 file binding.

## 3. Local inspection commands

- [x] 3.1 Implement both `source` verbs using the same Java checks. On both launch paths assert exact streams and status for the design example, blocked processing, unresolved review, malformed or unreadable files, unknown versions and invalid arguments. Check that inspection never opens an artifact or echoes sensitive input.
- [x] 3.2 Document the commands, reserved prefix, exit codes, sample output and scope limits in Audit documentation. Link from README.md, update ARCHITECTURE.md and DEVELOPMENT.md and repeat each documented command with synthetic files.

## 4. Integration verification

- [x] 4.1 Run `mvn -pl lingua-bg-audit -am clean verify` and `mvn clean verify` on JDK 25. Record counts, skips, empty phases and environmental failures separately. Verify Java targets, resolved dependencies, no new reactor edges and no parser types in public signatures.
- [x] 4.2 Run `mvn -f lingua-bg-core/pom.xml clean install` then `mvn -f lingua-bg-audit/pom.xml clean verify`. Check the packaged schema, classpath and named-module callers, both source commands and legacy help, version and RDF smoke results including `bg: 5`.
- [x] 4.3 Reconcile the synthetic acceptance matrix, documentation and delta against observed results. Review JPMS exports, resource ownership, failure privacy and CLI compatibility. Record evidence and run `openspec validate define-audit-source-scope --strict`.
