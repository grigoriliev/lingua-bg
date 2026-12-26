# Design

## Context

BgDictionary resolves form links by lemma ID but walks higher entry IDs until the next lemma for lexeme traversal. WordEntry assigns IDs at construction across the JVM. Text files reconstruct links from order. Object streams preserve the original IDs without advancing the counter. These behaviors date to the original dictionary implementation and Core extraction (5935e07 and a3e29e3).

At BGLangTools revision `8548a53`, BgOfficeScanner and DictWikiModel add the lemma, construct an array of forms using its ID and insert each WordEntry. In the bundled UTF-8 dict.dat, 34,919 of 65,376 lexemes contain a spelling with multiple UIDs. Among 1,082,971 entries there are no repeated spelling–UID pairs within a lexeme. This makes ambiguous analyses a separate case from exact duplicate retention.

## Goals / Non-Goals

**Goals**

Make failures reproducible on JDK 17 with synthetic data and show which baseline changed. Keep contract tests, observations and known defects distinguishable.

**Non-Goals**

Exclude production fixes, concurrent dictionary access guarantees, lemma-only files, external corpus integration, legacy package migration and Audit tests.

## Decisions

1. Pin test-scoped JUnit Jupiter and compatible Surefire in Core alone. Enable failIfNoTests. Use separate test classes under src/test/java and default sequential execution. Maven runs these checks automatically, while the existing manual consumers still cover packaged Java 11 and JPMS access. Leave production descriptors and compiler targets intact.
2. Build small independent dictionaries. Assert relative ID order and explicit links, avoiding counter resets and assumptions about the first ID. Compare forms positionally because Lexeme.sameAs ignores order. Compare unordered lookup results by ID set with a separate length check.
3. Derive literal UIDs from the documented bit layout and verify against the unchanged source. Pair these with feature replacement and supported tag round trips. Encoder-generated expectations alone can conceal a coordinated format change.
4. Keep reviewed UTF-8 bytes and a trusted baseline snapshot under src/test/resources with provenance and regeneration instructions. Compare exported text byte for byte and restored snapshots by observable entries across all indexes. Java object stream bytes can vary. Also round-trip fresh files in temporary directories. Track stream closure explicitly and inspect resulting state because some I/O failures only print diagnostics.
5. Give known defects dedicated test classes and a known-defect tag. Run them by default with passing assertions for observed outcomes. Include a late form linked to an earlier lemma, I/T/R rendering versus typed parsing, and ID reuse after loading. Create a snapshot starting at ID 1 in a clean JVM and load it before constructing any entries in a second clean JVM. Check child exit codes and explicit observations with a timeout. Shared JVM state can mask the collision.

6. Reproduce the scanner call sequence using Core APIs. Construct all forms with the returned lemma ID before inserting any. Include a second lemma to bound traversal. Use the three видя values in the persistence scenario as independent literals from dict.dat. Check type 181 and distinguish the two inflected analyses by person. Compare remapped links after import.
7. Model BgWordFormGenerator’s pronouns.dat and verbs.dat loaders with short in-memory UTF-8 streams. Use a separate input for each loading pattern, including a synthetic repeated type 142 group with distinct headwords to exercise header inheritance. Compare decoded features and explicit header types so synthetic tag types cannot pass unnoticed. Check closure with a tracking stream and inspect stored entries after malformed input because the loader catches and prints exceptions. Keep diagnostic wording out of assertions.
8. Keep examples and provenance in Core. Never scan a sibling checkout, fetch data, copy a full corpus or conditionally skip tests based on external resources. A maintainer can compare the full dictionary manually outside Maven if available.

## Risks / Trade-offs

- A fix can fail an observation test. Review the change deliberately and replace the old observation with a regression test for the approved behavior. Defect observations confer no compatibility guarantee.
- Truncated text can leave completed entries behind. Record the retained prefix and stream closure separately from successful imports without freezing diagnostic wording.
- WordEntry lacks an explicit serialization version. Document the fixture revision and JDK, restrict loading to controlled data, and investigate incompatibilities before regenerating fixtures.

## Migration Plan

Run the suite against unchanged production sources before merging. Rollback removes the Core test configuration, fixtures, tests and corresponding documentation. No consumer data conversion is needed.
