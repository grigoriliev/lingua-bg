# Design

## Context

`StressUtils` counts accents in NFD. Its first-match method returns a
grapheme start in UTF-16 using `BreakIterator`. For standalone `ѝ` it
explicitly returns index zero. A count of one also includes `к\u0301`.
The module exports only `eu.ideya.lingua.bg.core`. See [the proposal](proposal.md)
for why A2 needs a separate contract.

## Goals / Non-Goals

Keep one spelling sufficient to reproduce the result. Callers can compare
vowel numbers across different accent conventions and still display the
original. Core makes no decision about word eligibility, linguistic
correctness, homographs or the denominator of a coverage measure.

## Decisions

### One immutable result with a static factory

Propose a final `BulgarianStress` class in the existing export with
`static BulgarianStress analyze(String spelling)`. Expose the following
public accessors.

| Accessor | Type | Meaning |
| --- | --- | --- |
| `original()` | `String` | Exact supplied text |
| `comparisonSpelling()` | `String` | Derived NFC key |
| `positions()` | `List<Integer>` | One-based marked vowel numbers |
| `isStandaloneGraveI()` | `boolean` | Whole-input exception |
| `malformedMarks()` | `List<MalformedMark>` | Diagnostics in input decomposition order |

Use a nested immutable `MalformedMark` with `int codePoint()`,
`int nfdCodePointIndex()` and `Reason reason()`. The nested enum has
`MISPLACED` and `REPEATED`. Give diagnostics value equality so canonical
variants yield comparable lists. Keep constructors private and use
defensive list copies. A single status enum for the result would hide
cases where valid positions and errors coexist.

Use Java 11 classes and per-call state. Records would raise the production
target. Exporting the utility would expose legacy offsets and unrelated
helpers as supported module API. Leave it unchanged and characterize it
first, including its differing null handling across methods.

### Separate comparison, display and diagnostic coordinates

Keep the original string. Check the entire canonically normalized input
for `ѝ` or `Ѝ` before removing accents. Scan the NFD representation by
code point, grouping Unicode mark categories Mn, Mc and Me with their
preceding base. Leading marks have no base. For classification, omit
acute and grave from a temporary copy of each group and recompose to
NFC. This restores `й` before counting vowels. Counting decomposed
`и` directly would shift later positions in `майка́`.

Use the explicit Cyrillic vowel set in the [specification](specs/bulgarian-stress/spec.md).
For a vowel, record one position for the first accent. Copy all other
code points to the comparison text, reporting every additional accent
on a vowel and every accent without a vowel. Finish in NFC. A global
accent replacement would erase evidence the caller wants to keep.

Use the NFD code point index for diagnostics so precomposed and
decomposed inputs give identical locations. For example, the acute on
`й\u0301` is at NFD index 2. A UTF-16 index into the supplied text would
differ for `и\u0306\u0301`. Document the coordinate system on the accessor.

### Keep analysis independent of dictionary state

No shared counters, caches, locale settings, streams or external data.
Temporary storage depends only on the current spelling. Constructing
a `WordEntry` would increment its static counter even without insertion.
Leave dictionary operations, packed labels, serialization and module
dependencies unchanged. A3 can add its own Audit module requirement later.

## Risks / Trade-offs

- A retained extra accent can make a malformed key resemble a valid
  marked input. Callers must inspect diagnostics before grouping and
  must analyze the original each time.
- NFD indices cannot directly slice the original string. Use the original
  for display and the normalized view for diagnosis.
- Unicode data can vary across Java runtimes. Exercise decomposed forms,
  breve and mixed marks in the packaged consumer on supported runtimes.
