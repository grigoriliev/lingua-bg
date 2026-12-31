# Lingua-BG roadmap

Can a curator retrieve more Bulgarian forms with documented stress after
combining dictionaries? Can they still tell which entry each mark belongs
to, where it came from and what was lost in the conversion?

Start with two small archives. Count the marks, compare **all** spellings,
then follow one disputed form through alignment, evaluation and a query over
the exported graph. Use the same machinery for other supplied annotations.
A result of no improvement is useful.

The implementation baseline is `8d23201`. Today Interchange can project
local records to JSON Lines and Audit counts Turtle labels by language.
The active OpenSpec change `add-rdf-interchange` specifies Jena and Java 21.
The other changes, including the switch to RDF4J on Java 25, are proposals.
See [the specs](openspec/specs/) for current contracts and `openspec list`
for live status.

## What to build first

| Milestone | Changes in dependency order | What a curator can check |
| --- | --- | --- |
| [Count](#a-count-and-compare-local-resources) | A1 and A2, then A3. Design [M0](#m-reproduce-an-audit-from-a-repository-or-release) alongside A1. | Which occurrences in the synthetic archives carry marks? |
| [Repeat](#m-reproduce-an-audit-from-a-repository-or-release) | M0 → M1. Connect A3 when ready. Add M2 only for remote snapshots. | Which release, layer, fields and evidence may enter this run? Can it be replayed offline? |
| [Profile](#p-profile-the-sources) | M1 → P1. A3 → A4. Combine P1 and A4 in P2. | Which units and features are comparable? What disappears when we group by source family? |
| [Harmonize](#h-harmonize-and-align) | P2 and design review → H1 → H2 | Can we reconstruct each annotation and defend each merge? |
| [Evaluate](#e-evaluate-integration) | H2 → E1 | What does integration add or lose against three simpler approaches? |
| [Export](#l-export-and-test-linked-data) | H2 → L1 → L2 in parallel with E1. Review release after both branches. | Can ten queries recover the expected answers from the shareable subset? |
| [Read linked data](#r-bring-linked-data-into-the-same-audits) | On the proposed Rio path, R1 → R2. R2 and A3 → R3. | Can we bring an RDF dump into the same comparisons? |
| [Scale and migrate](#s-scale-comparisons-and-retire-the-old-loader) | S1 after A4, then S2 with R2 | Can larger inputs give identical answers? Can we retire the old loader? |

Start with **A1** while the RDF parser decision is open. **A2–A4 can ship on
Java 21** with existing readers. A1, A3 and R1 all touch the build contract.
Sync each before finalizing the next change to that spec. Bring R3 or S1
forward when selected inputs require RDF or exceed memory. A local RDF
writer in the study can exercise L1 without waiting for a parser migration.
Run M0 → M1 → P1 independently of the stress work. P2 shares A4’s grouping
logic but must work even when neither source contains a single stress mark.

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
  second consumer needs the same contract. Carry spelling, role, language,
  analysis and permitted source evidence according to the selected scope.
- **Acquisition** can start as an external step producing stable local files.
  Add a module only when several workflows need shared download or snapshot
  management. A parser never follows a link to acquire more data.
- **Study scripts** call a pinned Lingua-BG build. Exchange versioned JSON
  Lines and separate run reports. Keep selection decisions, approved mappings,
  reference sets, adjudication, statistical analysis, RDF vocabulary choices
  for publication and release decisions in the study. Start H1, H2, E1, L1
  and L2 there. Move reusable operations into the library through OpenSpec
  when a second use emerges. No new Maven module is needed to test the design.

## How this supports the resource study

| Research question | Objective | Lingua-BG contribution | Study responsibility |
| --- | --- | --- | --- |
| RQ1 · availability | O1 | M0–M1 identify exact inputs and exclusions | Screen releases, verify upstream rights and authorize use |
| RQ2 · content | O2–O3 | A2–A3 and P1 count eligible units by feature | Separate documented features from measured completeness |
| RQ3 · overlap | O2, O8 | A4 and P2 compare sets and families | Define comparable populations and test sensitivity |
| RQ4 · heterogeneity | O4 | P1–P2 expose collisions, rejected records and incompatible units | Review what can be mapped without loss |
| RQ5 · harmonization | O5–O7 | Typed observations and source evidence for H1–H2 | Justify the model, implement adapters and review links |
| RQ6 · benefit | O8 | Supply comparable inventories, matching decisions and retrieval evidence for E1 | Freeze baselines, estimate errors and report gains or losses |
| RQ7 · linked data | O9–O10 | R2–R3 support RDF input. Typed evidence feeds L1–L2. | Map, interlink, validate, test queries and document actual availability |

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

### Two more checks on the example

1. **Overlap without a stress filter.** Under A2's proposed spelling rule
   both sides have five keys. Four occur in both (`книга`, `вода`, `вълна`,
   `град`), so the union has six and Jaccard similarity is 4/6. A contributes
   `планина` alone and B contributes `река` alone. Dropping unmarked `град`
   or counting `планина` twice breaks the test.
2. **A false gain.** In a separate synthetic fixture give two noun entries
   the same spelling `вълна` and distinct identifiers and senses. Supply
   `въ́лна` only for the first. Looking up both entries by spelling can appear
   to cover two of two. Only one of two has supported stress. Add `вълна́`
   for the second and expect two supported answers and no conflict. Remove
   the distinguishing evidence and expect an unresolved match. Keep the
   original archives unchanged.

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
For full-trace inputs link evidence to the byte fingerprint, mapping and
policy versions, member positions, logical record and optional subrecord.
Apply M0 to study inputs before collecting positions or writing values.
Use aggregate comparisons only where permitted and sufficient. Write
lexical data only in the requested findings file. Omit raw values and private paths
from the separate run summary.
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
Keep vocabulary selection for input audits in Audit.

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
evidence where permitted. Do not assume every label is a lemma or every RDF
statement a word. When language or role belongs to a linked entry, require
a scoped join before classifying a form. A literal tag alone cannot prove
entry membership.

**Done when** the Turtle replacement for A gives the same stress totals and,
with A4, the same comparison decisions. An English label, an unrelated
predicate and a different named graph exercise the filters. An anonymous
subject in a second payload cannot be joined to one in the first by label.

## M. Reproduce an audit from a repository or release

### M0 · `define-audit-source-scope`

**Audit · design alongside A1 · before using study inputs**

Start with a local manifest for one source. Distinguish distribution, version,
layer, file digest and upstream family. A file can appear in two releases.
A derived annotation can have several parents or uncertain ancestry. Record
reviewed permissions for processing, retention and sharing separately, with
credit, notices, review reference and permitted fields. A catalogue listing,
licence string or successful parse alone grants no permission.

**Done when** an unresolved layer cannot enter a study run. An unordered,
lemma-only fixture leaves no sentence, ordering, offsets or record links in
outputs, diagnostics or scratch files, even on failure. Test this before
enabling [record reports](lingua-bg-interchange/README.md#extraction-provenance).
If the permitted evidence cannot support the requested audit, stop and give
the reason. Keep synthetic development fixtures independent of acquisition.

### M1 · `add-audit-source-manifests`

**Audit · new `audit-sources` · needs M0 · use A3 for the stress check**

Let either side of an audit name a collection of local files from a pinned
checkout or release. Record a stable order, source IDs, revision or release,
byte identities, member selections and the mapping for each input. Carry
declared rights references without inferring permission. Keep the manifest
separate from [version 1 profiles](openspec/specs/resource-profiles/spec.md),
which project one local source to JSON Lines. Pin the tool revision, JAR
digests, runtime, command, scope and policy versions alongside the profile
and configuration hashes. Record input encoding, failed attempts, output
hashes and completion status. Verify both data and report after closing.

**Done when** a checkout containing a word list, a zipped dictionary and an
unrelated file reproduces the same selected payloads offline in another
directory. With A3, verify that the counts also agree.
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

## P. Profile the sources

### P1 · `profile-lexical-features`

**Audit · needs M1 · exploratory**

Start with a TSV containing lemma, form, POS and a source tag. Reuse
[profiles](openspec/specs/resource-profiles/spec.md) for field selection.
In Audit, expand repeated fields to typed observations. Keep the distinction
between a spelling, lemma, entry, inflected form, paradigm, multiword unit,
title and subword. Count only the units the input identifies. Add XML,
JSON and CoNLL-U mappings as selected layers demand them.

For each source, unit and feature, report eligible and observed counts,
exclusions and reasons. Include morphology, stress, pronunciation and its
notation, syllabification, senses, translations, identifiers and frequency
with its scale. Separate missing, unverified, inapplicable and conflicting
evidence. Keep unmeasured features explicit. Never generate missing marks,
phonemes or syllables. Check that permitted sources really supply comparable
stress evidence before planning a retrieval comparison.

**Done when** a TSV header and two rows with the same spelling and different
POS tags give two analyses, one spelling and one filtered header. For an
XML adapter check one entry with two forms. For CoNLL-U count integer word
rows separately from ranges and empty nodes. Keep FORM and LEMMA distinct.
Reject unsupported extra columns explicitly. A fatal read error leaves the
unread remainder unknown. Report progress and the failure without claiming a
complete reject rate. See [extraction accounting](openspec/specs/extraction-provenance/spec.md).

### P2 · `compare-lexical-inventories`

**Audit · needs P1 and A4**

Reuse A4 grouping for all eligible keys, including unmarked ones. For each
comparable unit, emit sizes, intersection, union, unique contributions and
Jaccard similarity. Record undefined ratios for empty unions and explain
incomparable pairs. Compare original and normalized keys. Surface collisions
involving case, whitespace, mixed scripts, stress and multiword boundaries.
Keep original values where permitted. Repeat by upstream family and rule.

**Done when** the [overlap example](#two-more-checks-on-the-example) holds.
Adding a mirror preserves both credits and adds zero unique keys or independent
families. A later edition in the same family can add keys. Report both effects.

## H. Harmonize and align

### H1 · Specify and test the canonical representation

**Study · after P2 and review of the observed differences**

Compare a schema-validated JSON Lines model with direct
[OntoLex-Lemon](https://www.w3.org/2016/05/ontolex/) and TEI Lex-0 mappings.
Use the same difficult cases to justify any intermediate representation.
Keep stable entry, form and sense IDs independent of spelling, input order
and Core's [construction order](openspec/specs/dictionary-lookup/spec.md).
For each assertion retain the target, feature, value, source evidence,
mapping version, annotation origin and rights layer. Preserve alternatives
and permitted source tags alongside mapped values.

**Done when** a shuffled import preserves identities and links. Every input
field in scope has a recorded outcome, including partial mappings, losses and
schema failures. Two sources can support one value. Removing one source from
a derived view leaves the other support intact. Regenerate each compatible
layer separately and reconcile retained identifiers and provenance.

### H2 · Review candidate alignments

**Study · needs H1 and a frozen comparison design**

Use spelling to find candidates. Compare language, role, lemma, POS,
morphology, identifiers and sense evidence where available. Record accepted,
rejected and unresolved links with reasons and rule versions. Keep competing
analyses available. Distinguish legitimate variants from contradictions on
the same confidently matched form. Keep the original inputs immutable.

**Done when** the [two noun entries](#two-more-checks-on-the-example) pass.
A conflicting pair on one identified form remains visible, and the same
two values on distinct homographs trigger no conflict. Withhold the feature
under test from matching in a sensitivity check for circularity.

## E. Evaluate integration

### E1 · Compare four methods on identical reference units

**Study · design before evaluation · run after H2**

Freeze eligibility, matching rules, reference IDs per feature, tie handling,
sampling, adjudication, uncertainty and stopping rules before scoring.
Compare the best individual source per feature, a simple union, spelling-only
deduplication and provenance-aware integration. Ask for the existing stress
patterns of each requested form. Record ambiguous, unsupported and conflicting
answers separately from supported retrievals. Also report mapping losses and
alignment errors. An increase in spelling coverage alone cannot show accuracy.

**Check the ceiling.** With identical inputs and spelling keys, a union
already contains every observed spelling. If integration returns a new
spelling, trace it to a changed key, generated value or scope error.
Measure whether linking helps a caller retrieve the right annotation for
a specific entry without inheriting a homograph’s mark.

**Done when** each method reports numerator and common denominator per
feature. Report integrated minus best coverage in percentage points, including
zero, negative and undefined results. Repeat by family and matching rule.
Review a stratified sample including ordinary, ambiguous, homographic,
POS-divergent and stress-distinguished cases. Report precision with sampling
uncertainty. Only report recall and F1 with an independent reference capable
of revealing missed matches. If a comparison lacks evidence, record why.

## L. Export and test linked data

### L1 · Map the integrated assertions to RDF

**Study · needs H2 · independent of RDF input support**

Test OntoLex-Lemon entries, canonical and other forms, written and phonetic
representations and senses. Justify extensions for stress or syllabification.
Give assertions stable identifiers so [PROV-O](https://www.w3.org/TR/prov-o/)
can trace individual values to sources and mapping activities. Describe
distributions with [DCAT](https://www.w3.org/TR/vocab-dcat-3/). Type external
links by evidence for equivalence, relatedness or uncertainty. Spelling
alone never justifies `owl:sameAs`.

**Done when** the permitted Turtle export parses, preserves both sources
of a shared assertion and passes the intended [SHACL](https://www.w3.org/TR/shacl/)
constraints. A deliberately broken form link produces the expected violation.
Save violations, mapping losses, link-check outcomes and export hashes.

### L2 · Verify answers and prepare a release

**Study · query after L1 · review release after queries and E1**

Write ten [SPARQL](https://www.w3.org/TR/sparql11-query/) queries. Derive
expected bindings independently from a small canonical fixture before
running them against the exported graph.

| Query | What to recover | A test that catches a bad export |
| --- | --- | --- |
| CQ1 | Bulgarian entries | A title label alone contributes no entry. |
| CQ2 | Inflections of one entry | Exclude forms of a homograph. |
| CQ3 | Nouns, verbs and adjectives | An unmapped tag stays unclassified. |
| CQ4 | Forms with stress | Lemma stress cannot fill an unmarked inflection. |
| CQ5 | Sources of one annotation | Two providers survive triple deduplication. |
| CQ6 | Entries combining resources | Show releases and families separately. |
| CQ7 | Forms with conflicting stress | Include a true conflict and exclude the two homographs. |
| CQ8 | Entries with external identifiers | Separate verified links from candidates. |
| CQ9 | Words with pronunciation | Stress alone supplies no pronunciation. |
| CQ10 | Unavailable annotations | Check an explicit unit × feature inventory. Distinguish missing, unknown, inapplicable and withheld. |

**Done when** each query records expected and observed bindings, differences
or failure. Distinguish a successful empty answer from a failed query.
Repeat on the release view with its own expectations. Inventory catalogue,
canonical data and schema, mappings, shapes, RDF, queries, code, documentation,
credits, licences, persistent IDs and replay checks by layer. Record planned,
withheld and actually accessible items separately. Publication needs a human
decision and an access check before claiming availability.

## Later changes to choose by need

Start P1 with the TSV case below. Split out the other adapters when a
reviewed input requires them. Use synthetic fixtures for library tests.

| Candidate change | Prerequisite | First useful acceptance test |
| --- | --- | --- |
| `add-profile-word-observations` | M1, first part of P1 | Read a TSV column, XML forms or JSON fields through existing profile projections. Reconcile JSON Lines with record provenance, including a filtered header and two forms selected from one XML element. |
| `add-conllu-word-observations` | M1, as needed in P1 | Count integer word rows only, keep FORM and LEMMA separate, and retain sentence and row positions only if permitted. Avoid double-counting multiword tokens and empty nodes. |
| `join-ontolex-forms` | R3 and S1 | Connect entries to canonical and other forms even when the linking statement arrives last. Preserve graph scope, ambiguous links and permitted evidence. |
| `audit-lexical-quality` | A3 and A4 | Export a misplaced mark, suspicious script mixture and inconsistent variants as separate reviewable findings. Keep a legitimate stress variant without rewriting the source. |
| `compare-dictionary-analyses` | A4 and [Core lookup](openspec/specs/dictionary-lookup/spec.md) | Compare lemma and form inventories against a Core dictionary. Keep multiple UIDs for one spelling, distinguish missing forms from missing analyses and ignore process-local entry IDs. |
| `track-resource-releases` | A4 and M1 | Compare two releases under the same policy. Separate new entries from lost stress annotations and flag a changed mapping before interpreting the trend. |

### Experiments worth trying

- **Can we withdraw a source cleanly?** Rebuild a release view without one
  upstream family, including its derivatives. Diff assertions, credits, links
  and query answers. Keep independent support and explain every disappearance.
- **Can one missing answer explain itself?** Pick a gap from CQ10 and trace
  it back to a source omission, an excluded layer, a failed mapping, an
  unresolved match or a lost RDF triple. Seed one of each in a synthetic run.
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
to A1 and the shared example. Give each selected library change its own proposal,
spec deltas, design and verifiable tasks. Update R2 in place. Keep unselected
ideas here until their scope is clear.

For each library change, record the affected Maven checks and expected CLI or Java
output. Run `mvn -pl lingua-bg-audit -am clean verify` for Audit integration,
standalone verification for affected modules and `mvn clean verify` for build
changes. Report empty test phases explicitly. For caller-visible Interchange
changes include a runnable [developer guide](lingua-bg-interchange/DEVELOPER_GUIDE.md)
example and verify its output on the agreed JDK. Validate the change strictly,
review its evidence and documentation, then sync and archive it before relying
on its new contracts.
