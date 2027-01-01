# Tasks

## 1. Audit dependency and launch paths

- [x] 1.1 Read JAVA_STYLE.md before Java edits. Add matching Interchange coordinates and private JPMS requirement to Audit. Check Maven dependency tree, module resolution and SLF4J providers with Jena and Rio, retaining only the existing Audit export.
- [x] 1.2 Update DEVELOPMENT.md, ARCHITECTURE.md, ROADMAP.md and OpenSpec build context for the earlier A3 dependency. Install compatible Simplicity on JDK 25 and run `mvn -pl lingua-bg-audit -am clean verify`. Confirm both local prerequisites precede Audit and existing caller, source and Turtle tests pass on both launch paths.

## 2. Collection and review bindings

- [x] 2.1 Publish the collection schema and synthetic fixture generator with real pins for a text file and a ZIP. Validate positive and negative examples with Draft 2020-12 and independently check raw hashes. Keep existing M0 examples unchanged.
- [x] 2.2 Implement immutable borrowed-stream loading. Test independent sides, order, duplicate keys and IDs, malformed Unicode, versions, bounds, hash grammar, encoding and ownership on success and failure.
- [x] 2.3 Implement local path validation and metadata resolution. Test path escapes, links at each level, file collisions, missing and nonregular inputs, no network or discovery, and owned-file cleanup.
- [x] 2.4 Check metadata pins, M0 identity and profile agreement. Test swapped or changed reviews, equal bytes across releases, rights and field mismatches, and default and explicit profile settings against Interchange behavior.
- [x] 2.5 Preflight all entries with ScopeValidator. Prove a blocked later entry prevents even probing the first artifact or creating output. Test PROCESS, TRACE, RETAIN, language, fields, layer and review independently.
- [x] 2.6 Document the schema, trust assumptions, exact mapping checks and source-level scope in the Audit guide and Javadoc. Load the documented example with an external caller and verify both ordered IDs.

## 3. Byte verification and offline selection

- [x] 3.1 Implement bounded whole-file hashing before any traversal and recheck after traversal. Test independent byte counts and SHA-256, empty input, same-length replacement, an unselected ZIP change, mutation during a run and a last-file mismatch before the first visit.
- [x] 3.2 Implement ordered ResourceSource visits and deterministic inventory rows. Compare exact rows after relocation offline with a changed unrelated file. Cover duplicate names across and within archives, compression, nested steps and plain input.
- [x] 3.3 Test missing selectors, empty archives, limits and late corruption. Verify no success, no raw scratch, no leaked handles and no shared state under concurrent attempts. Stream a generated plain file larger than a constrained JVM heap and check the independent digest.
- [x] 3.4 Document selection order, hash passes, stability requirements and absence of lexical decoding. Check the published two-payload inventory against the synthetic run.

## 4. Run evidence and completion

- [x] 4.1 Implement attempt IDs, versioned events and software fingerprints. Verify observed packaged JAR hashes independently, distinguish unpackaged launches and test configuration vectors for relocation and mapping changes.
- [x] 4.2 Implement exclusive run creation, incremental output hashing, independent closed-file readback, detached receipt and Java recheck. Test matching counts, terminal status, missing or mixed files, truncation, substitutions and existing destinations.
- [x] 4.3 Inject admission, traversal, write, close, readback and receipt failures. Assert safe codes, failure events where writable and no valid completion. Inspect all streams, exceptions and temporary files for forbidden evidence using restricted fixtures.
- [x] 4.4 Publish report and receipt layouts, digest vectors and Java verify and recheck examples in the Audit guide. Run the examples on JDK 25 against packaged classes and confirm a changed report fails recheck.

## 5. CLI and compatibility

- [x] 5.1 Add the exact source verify branch. Extend Launch, SourceCommandTest and external caller fixtures for both paths. Assert VERIFIED on status 0, safe codes including DIGEST_MISMATCH on 1, exact usage on 2 and empty opposite channels.
- [x] 5.2 Update root and Audit READMEs with migration, offline commands and failure examples. Run them with fresh directories on both packaged launch paths. Confirm validate and explain remain declaration-only and legacy help, version and Turtle metrics are unchanged.

## 6. Integration verification

- [x] 6.1 On JDK 25 run `mvn clean verify` without installed project snapshots in an isolated Maven repository with prerequisites, and `mvn -pl lingua-bg-audit -am clean verify` with stale snapshots. Confirm current reactor artifacts win and test classes stay out of production JARs.
- [x] 6.2 Check isolated `mvn -pl lingua-bg-core clean verify` and `mvn -f lingua-bg-interchange/pom.xml clean verify`. Run `mvn -f lingua-bg-core/pom.xml clean install`, `mvn -f lingua-bg-interchange/pom.xml clean install` and `mvn -f lingua-bg-audit/pom.xml clean verify`. Record test counts, empty phases and environmental failures separately.
- [x] 6.3 Repeat DEVELOPMENT.md packaged Audit caller, M0 inspection and Turtle smokes with regenerated paths. Check the new offline replay and failure matrix against both deltas, review JPMS and target versions, and record compatibility and privacy evidence.
- [x] 6.4 Review implementation and documentation diffs against every scenario and run `openspec validate add-audit-source-manifests --strict`. Resolve discrepancies before sync.
