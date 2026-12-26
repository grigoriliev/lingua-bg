# Proposal

## Why

Core has no automated regression tests. A change to ID traversal or packed grammatical labels could silently alter lexeme membership or the meaning of saved dictionaries while still passing today's Maven build.

## What Changes

- Run JUnit Jupiter tests during Core's normal Maven test phase with an explicit Surefire version. Fail the Core test phase if no tests are discovered.
- Exercise all existing dictionary lookup scenarios and ordering boundaries on small Bulgarian fixtures, including BGLangTools’ pattern of constructing a batch of forms before adding them.
- Preserve distinct analyses of the same spelling through text exchange and check persisted verb UIDs against downstream examples.
- Exercise BTB grammar resources for pronouns and verbs of types 142 and 143. Keep all automated fixtures local to Core, with no external corpus or BGLangTools dependency.
- Establish independent reference values for grammatical encoding and fixtures for text and Java object persistence.
- Run known-defect cases separately identifiable in test reports. Document how to review them when behavior changes.

## Capabilities

### New Capabilities

- `grammatical-encoding` covers the current packed type and feature representation and supported BTB conversions, including typed resource loading.
- `dictionary-persistence` covers full dictionary text exchange and trusted Java snapshot restoration.

### Modified Capabilities

- `maven-reactor-build` requires Core verification to execute the characterization suite in reactor and standalone builds.

## Impact

Core contributors gain a build check. Dictionary callers and data producers gain documented baselines for existing behavior. The dictionary-lookup and java-compatibility requirements remain unchanged. Only the Core POM, test sources, test resources and documentation are in implementation scope. No breaking changes, runtime dependencies, JPMS changes, Audit changes, defect fixes or format migrations are proposed. Compatibility with arbitrary historical Java snapshots remains unresolved.
