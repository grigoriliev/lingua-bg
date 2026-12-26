# Tasks

## 1. Core test discovery and dictionary behavior

- [x] 1.1 Pin test-scoped Jupiter and Surefire in Core, enable failIfNoTests and add a spelling versus token count test. Verify discovery with `mvn -pl lingua-bg-core test` and confirm zero tests and a failing assertion each fail in a disposable copy.
- [x] 1.2 Cover all eight dictionary-lookup scenarios including duplicate modes, ambiguous spellings, exact case, missing keys and partial or conflicting tags. Compare results with each scenario in the focused lookup test run.
- [x] 1.3 Test consecutive lemmas, multiple forms, gaps in IDs and the final lexeme. Verify precise traversal order and boundaries on repeated runs without assuming absolute IDs.
- [x] 1.4 Update DEVELOPMENT.md and ARCHITECTURE.md to distinguish automated Core tests, manual smoke checks and Audit’s empty test phase. Run the documented standalone Core test command.

- [x] 1.5 Model BGLangTools batch construction with a returned lemma and preconstructed WordEntry array. Insert forms individually followed by another lemma and verify entry identity, order, links and traversal boundaries.

## 2. Grammatical encoding and BTB resources

- [x] 2.1 Check literal type values, suffixes a/b/c, invalid input and both boundaries. Verify the numeric examples in grammatical-encoding independently against the bit layout.
- [x] 2.2 Add fixed UID and decoding examples for nouns, adjectives, verbs, pronouns and numerals. Verify replacing features preserves unrelated bits and supported BTB tags render as expected.
- [x] 2.3 Test wildcard, trailing and conflicting tag positions. Check the different outcomes of differentTags and hasFeatures on a shortened candidate.

- [x] 2.4 Load self-contained UTF-8 streams through BTBUtils.loadGrammarTypeResource for type 90 pronouns and verbs of types 142 and 143. Verify tag features, header inheritance and replacement, ordered links, final group at EOF and stream closure.
- [x] 2.5 Exercise a lexical class mismatch and a missing tab after a completed group. Verify retained entries, absence of the offending row, caught parse failures and stream closure.
- [x] 2.6 Decode the three literal видя UIDs from the persistence scenario. Verify type 181 and distinct person values for the two forms. Document the source revision and reduced examples alongside the fixtures.

## 3. Persistence

- [x] 3.1 Add UTF-8 fixtures for empty and multi-lexeme dictionaries. Compare exact exported bytes including blank lines, Bulgarian text, decimal UIDs and final LF against the fixtures.
- [x] 3.2 Verify text import appends with fresh IDs, preserves duplicate forms and reconstructs links in order. Check stream closure on success, truncation and malformed numeric input, including retained entries and exception behavior.
- [x] 3.3 Add a trusted baseline snapshot and document its source revision, JDK and regeneration procedure. Run both baseline loading and fresh snapshot round trips over prepopulated dictionaries, checking replacement, order, IDs, links and spelling, UID and ID indexes.

- [x] 3.4 Round-trip the reduced видя example through UTF-8 text. Verify exact decimal UIDs, one spelling, three entries, ordered forms, remapped links and a single resolved lemma.

## 4. Known defects

- [x] 4.1 Add dedicated known-defect tests for a late form under the wrong traversal group and I/T/R typed parsing returning -1 despite rendering support. Verify both observations run by default and can be selected by tag.
- [x] 4.2 Reproduce post-load ID reuse with isolated writer and reader JVMs. Verify the first new entry collides with an existing ID and report child failures or timeouts distinctly.
- [x] 4.3 Document the tagged run and review procedure for intentional fixes in DEVELOPMENT.md. Run the command and confirm only defect cases appear.

## 5. Integration and compatibility

- [x] 5.1 With compatible Simplicity on JDK 17 run `mvn -f lingua-bg-core/pom.xml clean verify`, `mvn -pl lingua-bg-core clean verify` and `mvn clean verify`. Run Core verification in a checkout isolated from BGLangTools and external datasets. Check Core reports for all groups including BTB cases with no fixture-dependent skips, recording empty phases and environmental failures separately.
- [x] 5.2 Check class file versions 55 for Core production and 61 for tests. Inspect the JAR, exports and runtime dependency tree for leaked fixtures, test classes or test dependencies.
- [x] 5.3 Run the documented install and packaged Core smoke checks on Java 11 and 17 on both paths. Verify standalone Audit after installing Core and check the documented Turtle counts and CLI status.
- [x] 5.4 Review the diff for unchanged production APIs, formats and Audit behavior. Cross-check scenario coverage and run `openspec validate establish-core-characterization-tests --strict`.
