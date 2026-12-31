# Proposal

## Why

Audit still relies on manual smoke checks. Before adding audits or replacing Jena, contributors need a reproducible baseline for Java callers and for scripts that depend on the exact output and exit status of `rdf.labels`.

## What Changes

- Turn the [A1 examples](../../../ROADMAP.md#a1--establish-audit-characterization-tests) and existing smoke cases into self-contained JDK 25 tests. Exercise the exported API and CLI on the classpath and module path.
- Record graph equality, tag case, relative IRI resolution, selection, diagnostics and failures. The packaged Jena 6.4.0 command already prints `bg: 5` for six assertions on both paths.
- Make the default Audit test phase fail on missing tests or failed assertions. Document how to repeat the checks and review changes to observations.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `rdf-label-audit` covers the Java caller baseline and additional observable CLI cases alongside existing selection, format and language scenarios.
- `maven-reactor-build` requires Audit tests in standalone and reactor builds.

## Impact

Only Audit test sources, fixtures, Maven test configuration and developer documentation change. Builds that silently discover zero Audit tests will fail. No production dependency, export, signature, data or CLI change is proposed. Keep Jena, the local loader and its existing limitations. Stress analysis, study inputs and migration are separate changes. Whether scripts rely on quirks such as the unknown-ID diagnostic remains unknown. Review any correction separately.
