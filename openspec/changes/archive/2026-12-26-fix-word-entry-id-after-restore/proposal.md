# Proposal

## Why

KnownDefectTest shows that a fresh JVM restores книга and книги with IDs 1 and 2, then assigns ID 1 again. Adding the new lemma can overwrite книга in the ID index while its spelling and grammatical UID still point to the original entry.

## What Changes

- Advance subsequent allocations past every restored ID without lowering the existing class-wide counter.
- Preserve stored IDs, lemma links, grammatical UIDs and order when callers append a lexeme.
- Replace the two-process defect characterization with regression coverage and update the documented limitation.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dictionary-persistence` gains a guarantee for entry allocation after trusted snapshot restoration.

## Impact

Core callers constructing WordEntry directly or through BgDictionary after restoration may see higher IDs, including in other dictionaries sharing the allocator. No public signature, dependency, file format or Audit changes are planned. Compatibility with the current serialized fixture is required. Older package names remain unverified. Concurrent mutation, integer exhaustion and repair of already damaged dictionaries are outside scope.
