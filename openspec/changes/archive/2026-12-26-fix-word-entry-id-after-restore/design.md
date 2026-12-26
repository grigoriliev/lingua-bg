# Design

## Context

WordEntry assigns IDs with ++counter at construction. Java deserialization restores instance fields without running that constructor. BgDictionary indexes by ID and traverses increasing IDs until the next lemma. See proposal.md for the failure case.

## Goals / Non-Goals

Keep allocation consistent across sequential reads and construction in the same class loader. Preserve IDs even when different snapshots contain overlapping values. Merging snapshots, changing equality and making dictionaries thread-safe are outside scope.

## Decisions

Use a private WordEntry.readObject(ObjectInputStream) hook. After defaultReadObject succeeds, set counter to Math.max(counter, id). The maximum is independent of encounter order and gaps. Empty snapshots leave it unchanged. The constructor still performs the increment. Leave stream closure and exception handling with the existing reader.

Using widMap.lastKey() after loading would avoid per-entry work but would require exposing a counter update to BgDictionary and handling empty maps separately. A new non-private method on WordEntry could also change its computed serialVersionUID. A private hook keeps that calculation stable and covers standalone deserialization. Counting entries fails for sparse IDs.

Keep serialized fields and the three-map stream layout unchanged. The hook needs only Java 11 APIs. Core exports, dependencies, Java 17 tests and Audit build settings stay unchanged.

## Risks / Trade-offs

- A failed read or standalone entry read can advance the shared counter. Allow gaps and never roll back IDs. Continue to accept only trusted input.
- Concurrent increments and restores can race. Keep the existing sequential usage assumption. Synchronizing the hook alone would leave other writes unprotected.
- An ID at Integer.MAX_VALUE leaves no larger int. Limit the guarantee to representable successors.
- A serialization compatibility regression would prevent existing users from loading data. Verify the unchanged dictionary.ser fixture alongside a new round trip.

## Migration Plan

Deploy the updated Core JAR without rewriting snapshots. Rolling back restores the collision risk, so avoid appending after restoration on older builds.
