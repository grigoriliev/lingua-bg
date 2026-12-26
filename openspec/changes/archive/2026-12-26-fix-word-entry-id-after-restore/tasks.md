# Tasks

## 1. Restore and extend Core dictionaries

- [x] 1.1 Move the two-JVM case from KnownDefectTest to PersistenceTest. Extend SnapshotProbe to append гора and гори and verify IDs 3 and 4, four tokens, object identity across all three indexes, lemma resolution and ordered forms. Confirm the old build fails on ID reuse.
- [x] 1.2 Add isolated allocation cases for restored IDs 1 and 7, a prior allocation of 12 followed by restoring IDs 1 and 2, and an empty snapshot after ID 5. Assert next IDs 8, 13 and 6 respectively.
- [x] 1.3 Add the private WordEntry deserialization hook described in design.md. Run `mvn -f lingua-bg-core/pom.xml test` on JDK 17 and verify the new scenarios, unchanged dictionary.ser and fresh round trip all pass.
- [x] 1.4 Update ARCHITECTURE.md, DEVELOPMENT.md and the dictionary-persistence baseline note to describe the fixed behavior and regression location. Check that the known-defect group still covers only late forms and asymmetric parsing.

## 2. Integration and compatibility

- [x] 2.1 Review the diff for unchanged serialized fields, stream ownership, UID encoding, public signatures and JPMS exports. Run `mvn -pl lingua-bg-core clean verify` and confirm Core tests ran.
- [x] 2.2 With compatible Simplicity installed, run `mvn clean verify` and `mvn install` from the root. Run the DEVELOPMENT.md Core classpath and module-path smoke checks on Java 11 and 17. Report any environmental failures and the empty Audit test phase separately.
- [x] 2.3 Compare the scenario results with the delta and run `openspec validate fix-word-entry-id-after-restore --strict` before syncing.
