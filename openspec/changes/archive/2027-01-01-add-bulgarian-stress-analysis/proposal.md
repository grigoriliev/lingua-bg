# Proposal

## Why

The roadmap's two spellings `въ́лна` and `вълна́` share a comparison spelling
but place stress on different vowels. Core's unexported `StressUtils` counts
accents even on consonants and standalone `ѝ`, so a count alone cannot tell
future Audit callers which vowel positions a source documents.

## What Changes

- Characterize the existing utility before adding a separate Java 11 API
  in `eu.ideya.lingua.bg.core` for one supplied spelling.
- Return the exact input, a case-sensitive comparison spelling and every
  marked vowel's one-based number. Treat acute and grave on the same
  vowel alike and preserve unrelated distinctions such as `й` versus `и`.
- Distinguish standalone `ѝ` from plain `и` and from lexical stress across
  canonical representations and capital letters.
- Keep misplaced and repeated marks in the comparison spelling and report
  them separately. Remove only valid stress marks.

## Capabilities

### New Capabilities

- `bulgarian-stress` defines how Core callers recover supplied stress
  evidence and compare spellings independently of dictionary lookup.

### Modified Capabilities

None.

## Impact

Java applications can opt in through Core's existing export. Commit
`ec4603d` introduced `StressUtils` in `core.util`. Classpath use outside
this repository is unknown, so keep its signatures and behavior intact.
No breaking change, new dependency or module descriptor change is planned.

Dictionary keys remain exact. Analysis leaves entry IDs, lemma order,
grammatical UIDs and persistence untouched. Audit will own input selection,
coverage (A3) and comparisons between sources (A4). This change adds no
CLI, archive handling, Interchange behavior or inference of missing stress.
