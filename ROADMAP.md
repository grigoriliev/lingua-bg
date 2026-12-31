# Lingua-BG roadmap

First, let a curator point Audit at a dictionary inside a ZIP and count the
entries that carry a stress mark. Then let them compare two archives and
export the stressed forms missing from the second, with enough evidence to
find the original entries.

This roadmap starts from `8d23201` and the active OpenSpec change
`add-rdf-interchange`. Its current plan specifies Jena and Java 21.
The other changes and the switch to RDF4J on Java 25 are proposals. Use
[the specs](openspec/specs/) for current contracts and `openspec list` for live
status.

## What to build first

| Milestone | Changes in dependency order | What a curator can do |
| --- | --- | --- |
| [Count](#a-count-and-compare-local-resources) | A1 and A2, then A3 | Measure marked occurrences in archived word lists and Hunspell dictionaries. |
| [Compare](#a-count-and-compare-local-resources) | A4 after A3 | Export missing words, missing stress and differences in stress placement separately. |
| [Add linked data](#r-bring-linked-data-into-the-same-audits) | R1 then R2, with R3 after both R2 and A3 | Run the same audits on a Linked Open Data (LOD) dump. Combine R3 with A4 to compare RDF against Hunspell. |
| [Repeat](#m-reproduce-an-audit-from-a-repository-or-release) | M1 after A3, then M2 | Audit a repository revision or a release again, even if the upstream files change. |
| [Scale and migrate](#s-scale-comparisons-and-retire-the-old-loader) | S1 after A4, then S2 with R2 | Compare collections larger than memory and retire Audit's direct Jena dependency once the old metrics agree. |

Start with **A1** while the existing RDF plan awaits a parser decision.
**A2–A4 can ship on Java 21** with the existing readers. If RDF is the immediate
priority, do R1 and R2 after A1, then resume A2–A4 on the new baseline.
A1, A3 and R1 all touch the build contract. Sync each before finalizing the
next change to that spec.

## Module boundaries

The arrows show the proposed Java dependencies. Audit orchestrates the work.

```text
lingua-bg-audit
    +---> lingua-bg-interchange    Visit payloads, decode records, write results
    +---> lingua-bg-core           Analyze Bulgarian spellings and morphology
```

- **Interchange** preserves the supplied evidence, including duplicates, marks,
  order and graph context. Keep it independently buildable without Core, Audit
  or Simplicity. Keep language rules and RDF vocabulary choices out of codecs.
- **Core** supplies pure operations on a spelling without creating a dictionary
  or allocating a `WordEntry`. Keep its Java 11 runtime, packed UIDs, exact
  dictionary keys, lemma ordering and persistence formats.
- **Audit** decides what counts as a word, which records qualify, how to compare
  them and which findings to emit. Keep a word observation internal until a
  second consumer needs the same contract. Keep raw spelling, role (form or
  lemma), optional language and analysis, and source position together.
- **Acquisition** can start as an external step producing stable local files.
  Add a module only when several workflows need shared download or snapshot
  management. A parser never follows a link to acquire more data.

## One example to carry through the changes

Make two synthetic ZIP archives. In A, put the following six lines in
`words.txt`. In B, put the five entries and their count in `bg.dic`. Treat
both as Bulgarian forms and match spellings case-sensitively.

| A, one form per line | B, Hunspell entries after the header `5` |
| --- | --- |
| кни́га | книга/A |
| вода́ | вода́ |
| въ́лна | вълна́ |
| град | град |
| планина́ | река́ |
| планина́ | |

For the LOD milestone substitute this `words.ttl` in A. Select Bulgarian
`rdfs:label` literals in the default graph. The last line asserts the same
triple twice.

```turtle
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
@prefix ex: <https://example.org/bg/> .
ex:book rdfs:label "кни́га"@bg .
ex:water rdfs:label "вода́"@bg .
ex:wool rdfs:label "въ́лна"@bg .
ex:city rdfs:label "град"@bg .
ex:mountain rdfs:label "планина́"@bg, "планина́"@bg .
```

| Question | Expected result |
| --- | --- |
| How many eligible occurrences carry stress? | A has 5 of 6. B has 3 of 5. The Hunspell header and flag contribute no words. |
| How many distinct spellings have at least one marked occurrence? | A has 4 of 5. B has 3 of 5. |
| Which stressed spelling from A is absent in B? | One finding for `планина́`, supported by two occurrences. Reversing the inputs finds `река́`. |
| Which spelling is present but unmarked in B? | `кни́га` against `книга`. |
| Where do the observed stress positions differ? | `въ́лна` and `вълна́`. Review the meanings before suggesting a correction. |
| What agrees? | `вода́` has the same mark. Both sources give `град` without one. |
| What does the existing `rdf.labels` audit report on the plain Turtle file? | `bg: 5`. It counts distinct graph statements. The new occurrence audit sees six. |

The existing [Interchange CLI](lingua-bg-interchange/README.md#extract-command)
can already extract A and B using `text` with `line: true` and `hunspell-dic`
with `path: ["word"]`. On JDK 21 the packaged classpath and module-path runs
returned six and five forms respectively. The legacy Turtle audit printed
`bg: 5` on both paths. The stress results are targets for the proposed changes.
A3 counts occurrences, A4 adds distinct spellings and comparisons, and R3
accepts the RDF source.

This comparison measures **evidence in the selected records**. An absent
spelling may still be generated by an affix rule, and a shared spelling can
represent different lexemes. The first release makes neither inference.

## A. Count and compare local resources

### A1 · `establish-audit-characterization-tests`

**Audit · [`rdf-label-audit`](openspec/specs/rdf-label-audit/spec.md), [`maven-reactor-build`](openspec/specs/maven-reactor-build/spec.md) · ready now**

Turn the [manual smoke checks](DEVELOPMENT.md#smoke-checks) into self-contained
tests before changing the loader. Today [the CLI](lingua-bg-audit/src/main/java/eu/ideya/lingua/bg/audit/LinguaBGAudit.java)
loads a local Turtle file into one Jena model. Only `rdf.labels` is registered.
Capture the exported API and the CLI's actual behavior on both launch paths.

**Done when** the six-label example prints `bg: 5`, two subjects with the
same label count twice, and tests cover language order, untagged literals, empty
graphs, nonliteral labels, `ttl/` aliases, unknown selections and exit codes.
Record how relative IRIs and tag case behave. Verification fails if no Audit
tests run. Any intentional CLI correction gets its own delta.

### A2 · `add-bulgarian-stress-analysis`

**Core · new `bulgarian-stress` · ready independently**

Expose a small API in the already exported Core package. Characterize
[`StressUtils`](lingua-bg-core/src/main/java/eu/ideya/lingua/bg/core/util/StressUtils.java)
first. Its package is private to the module and its mark detector alone cannot
decide whether a spelling supplies lexical stress evidence.

Return the original text, a derived comparison spelling, all marked positions
and any malformed marks. Define positions as one-based vowel numbers for
comparison. Retain the original marks for display. Propose case-sensitive
matching with canonical Unicode equivalence and removal of recognized stress
marks only. Treat acute and grave on the same vowel as the same position.

**Done when** tests distinguish `и` from standalone `ѝ`, treat `ѝ` and
`и\u0300` alike, preserve `й`, and cover capitals, repeated marks, marks on
consonants and multiple stressed vowels. Verify a Java 11 consumer and the
existing dictionary suites without changing lookup or serialization.

### A3 · `add-archive-stress-audit`

**Audit · new `word-observations` and `stress-coverage`, update `maven-reactor-build` · needs A1 and A2**

Add Interchange to [Audit's POM](lingua-bg-audit/pom.xml) and require both
Interchange and Core in [its module descriptor](lingua-bg-audit/src/main/java/module-info.java).
The POM already includes Core. Check that the reactor uses both local projects
and install both before verifying Audit standalone.
Use [`ResourceSource.visit`](lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceSource.java)
and typed readers directly. Start with one form per text line and
`HunspellDicRecord.Entry.word()`. Select the format and any nested members
explicitly. Skip and count layout records, headers and out-of-scope phrases.
Keep affixes separate.

Offer an explicit stress audit through Java and the CLI. Keep the existing
Turtle invocation's default selection unchanged when registering new audits.
Share one traversal across compatible counters. Define coverage as marked
occurrences divided by eligible occurrences. Count a word with multiple marked
vowels once and flag it for review. Report standalone `ѝ`, malformed marks
and other exclusions outside the denominator. Show counts and leave coverage
undefined when the denominator is zero.

**Done when** the first row of the example results holds for plain and archived
inputs in bounded heap. Repeated member names have distinct positions. A
missing requested member or late archive integrity failure yields no success
summary. Keep only counters for this mode, with no collection of unique words.

### A4 · `compare-stressed-forms`

**Audit · new `word-comparison` and `audit-findings` · needs A3**

Accept independently configured A and B. Group by language, role and comparison
spelling, using an explicit language for untagged sources. Preserve all observed
stress patterns and multiplicities. For each marked key in A, distinguish
absence in B, only unmarked evidence in B, disjoint marked variants, partial
overlap and full coverage. Reverse the direction to inspect B-only evidence.
Keep malformed or ambiguous evidence available for review.

Keep the public `Audit<T>` and numeric `AuditResult` contracts usable. Stream
findings separately through Interchange, one JSON Lines object per selected
key in deterministic order. Offer a TSV word list for the missing-only case.
Link evidence to each input's byte fingerprint, mapping and policy versions,
member positions, logical record and optional subrecord. Write lexical data
only in the requested findings file. Omit raw values and private paths from
the separate run summary.
Use a new Audit report for two-source decisions. Preserve the existing
[single-source extraction report](openspec/specs/extraction-provenance/spec.md).

**Done when** all word-list results above reconcile, including two supporting
positions for one missing word. Adding `въ́лна` beside `вълна́` in B covers
the variant observed in A. Reject incompatible roles unless explicitly mapped.
Set memory and evidence limits. On a limit, malformed tail or failed
write, leave existing destinations intact and publish no successful result.

## R. Bring linked data into the same audits

### R1 · `adopt-jdk-25`

**Build · [`java-compatibility`](openspec/specs/java-compatibility/spec.md), `maven-reactor-build` · recommended after A1**

Propose one explicit compatibility break for the reactor, Audit and Interchange.
Build and run tests on JDK 25. Target Java 25 for Audit and Interchange and keep
Core production at Java 11. Update the developer guide verification instructions,
including the JDK 21 rule in [AGENTS.md](AGENTS.md), build docs and OpenSpec
guidance as part of this decision.

**Done when** standalone and reactor builds pass with compatible Simplicity,
class versions are 55 for Core and 69 for the other production JARs, and
packaged clients pass on both launch paths. Check the Core consumer on
11, 17, 21 and 25. Publish migration instructions for Java 21 callers.

### R2 · `add-rdf-interchange` (active)

**Interchange · `rdf-interchange`, `resource-interchange`, `resource-profiles`, `extraction-provenance` · Rio requires R1**

Use `$openspec-update-change add-rdf-interchange` before resuming implementation.
Prefer RDF4J Rio 6.1.0 behind the existing Java API boundary. It can supply
statement callbacks without registering each unknown datatype globally.
Update the proposal, design, tasks and applicable scenarios together.
Keep the Java 21 baseline for comparison and record a new one on Java 25.
Keep vocabulary selection in Audit.

Check filename-derived module names, the SLF4J provider and runtime
dependency conflicts while Audit still uses Jena. If the distribution risk is
unacceptable, revisit Jena with a private parser profile and prove that unknown
datatypes do not accumulate globally.

**Done when** the active change's tests pass, including strict RDF 1.1,
ordered duplicates, scoped blank nodes, named graphs, early callbacks,
borrowed streams, deterministic writing and constrained-heap runs. Run the
W3C syntax and graph fixtures plus negative extension cases. Parse actual RDF
in a named client and on the classpath. Help alone cannot verify parser loading.

### R3 · `add-rdf-word-observations`

**Audit · extend `word-observations` · needs A3 and R2**

Map selected literal objects to the same observations as text and Hunspell.
Select full predicate IRIs, language and graph explicitly. Start with
`rdfs:label` and `ontolex:writtenRep`. Preserve the subject and graph as
evidence. Do not assume every label is a lemma or every RDF statement a word.

**Done when** the Turtle replacement for A gives the same stress totals and,
with A4, the same comparison decisions. An English label, an unrelated
predicate and a different named graph exercise the filters. An anonymous
subject in a second payload cannot be joined to one in the first by label.

## M. Reproduce an audit from a repository or release

### M1 · `add-audit-source-manifests`

**Audit · new `audit-sources` · needs A3**

Let either side of an audit name a collection of local files from a pinned
checkout or release. Record a stable order, source IDs, revision or release,
byte identities, member selections and the mapping for each input. Carry
declared rights references without inferring permission. Keep the manifest
separate from [version 1 profiles](openspec/specs/resource-profiles/spec.md),
which project one local source to JSON Lines.

**Done when** a checkout containing a word list, a zipped dictionary and an
unrelated file reproduces the same counts offline in another directory.
Changing an included file fails verification. Identical member names from
different files remain traceable. With R3, include a local LOD dump in the run.

### M2 · `snapshot-remote-resources`

**Acquisition · new `resource-snapshots` · needs M1**

Make acquisition an explicit operation. Resolve a Git revision or fetch a
specific LOD distribution into an immutable local snapshot. Verify the bytes,
record their origin and hand M1 a local manifest. Refresh only on request.

**Done when** a moving branch or replaced download cannot alter a recorded
run, a partial download never becomes a usable snapshot, and the same audit
runs with network access disabled.

## S. Scale comparisons and retire the old loader

### S1 · `add-disk-backed-audit-comparison`

**Audit · extend `word-comparison` and `audit-findings` · needs A4**

Start with external sorting and a merge of ordered groups. Bound memory, open
files and scratch space, including the case of one word repeated millions of
times. Stream supporting positions separately when a group exceeds one record.
Consider a persistent index only for repeated queries against stable snapshots.

**Done when** both strategies produce identical findings and counts on the
same inputs. Test a dataset larger than heap, a single very frequent word,
disk exhaustion and interrupted cleanup. Counts alone still need no index.

### S2 · `migrate-rdf-label-audit`

**Audit · `rdf-label-audit`, `maven-reactor-build` · needs A1, R2 and exact grouping from S1**

Replace the Jena model path with Interchange statements. Deduplicate complete
label triples within the legacy graph, including subject identity, literal
language and datatype. Keep occurrence audits independent. Compare both paths
on the A1 fixtures and document any intentional behavior change before removing
Jena, unused module requirements and the model-specific dispatch.

**Done when** the old command, public callers and both launch paths pass the
compatibility suite, including five graph labels versus six observations.
Verify Audit's resolved dependencies and the standalone build from freshly
installed Core and Interchange artifacts.

## Later changes to choose by need

| Candidate change | Prerequisite | First useful acceptance test |
| --- | --- | --- |
| `add-profile-word-observations` | A3 | Read a TSV column, XML forms or JSON fields through existing profile projections. Reconcile JSON Lines with record provenance, including a filtered header and two forms selected from one XML element. |
| `add-conllu-word-observations` | A3 | Count integer word rows only, keep FORM and LEMMA separate, and identify the originating sentence and row. Avoid double-counting multiword tokens and empty nodes. |
| `join-ontolex-forms` | R3 and S1 | Connect entries to canonical and other forms even when the linking statement arrives last. Preserve graph scope, ambiguous links and all contributing positions. |
| `audit-lexical-quality` | A3 and A4 | Export a misplaced mark, suspicious script mixture and inconsistent variants as separate reviewable findings. Keep a legitimate stress variant without rewriting the source. |
| `compare-dictionary-analyses` | A4 and [Core lookup](openspec/specs/dictionary-lookup/spec.md) | Compare lemma and form inventories against a Core dictionary. Keep multiple UIDs for one spelling, distinguish missing forms from missing analyses and ignore process-local entry IDs. |
| `track-resource-releases` | A4 and M1 | Compare two releases under the same policy. Separate new entries from lost stress annotations and flag a changed mapping before interpreting the trend. |

### Experiments worth trying

- **Which archive should we review next?** Rank sources by additional stressed
  forms beyond the current collection. A mirror of an existing source should
  contribute zero new forms. Show conflicts and unknown rights separately.
- **Can a curator replay one finding?** Given a missing spelling, reconstruct
  its source observations and the filters applied on both sides. A skipped
  language should explain a gap without implying the word was absent everywhere.
- **Where does stress distinguish meanings?** Build a browsable collection of
  pairs such as `въ́лна` and `вълна́`. Show the source examples, grammatical
  analyses and linked senses side by side. Let reviewers record whether a pair
  represents different words, accepted variants or a likely error.
- **Can we test a dictionary change before accepting it?** Turn reviewed findings
  into a proposed patch. Preview affected lexemes in a disposable dictionary,
  check UID and lemma ordering, then rerun the audits. Keep approval and actual
  dictionary writes in a separate change.

## Starting a change

Use the [OpenSpec workflow](DEVELOPMENT.md#openspec-workflow). For example,
start with `$openspec-propose establish-audit-characterization-tests` and refer
to A1 and the shared example. Give each selected change its own proposal,
spec deltas, design and verifiable tasks. Update R2 in place. Keep unselected
ideas here until their scope is clear.

For each change, record the affected Maven checks and expected CLI or Java
output. Run `mvn -pl lingua-bg-audit -am clean verify` for Audit integration,
standalone verification for affected modules and `mvn clean verify` for build
changes. Report empty test phases explicitly. For caller-visible Interchange
changes include a runnable [developer guide](lingua-bg-interchange/DEVELOPER_GUIDE.md)
example and verify its output on the agreed JDK. Validate the change strictly,
review its evidence and documentation, then sync and archive it before relying
on its new contracts.
