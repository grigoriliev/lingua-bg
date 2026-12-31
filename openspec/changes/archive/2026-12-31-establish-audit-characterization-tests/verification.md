# Verification

JBR 25.0.5.1, Maven 3.9.9, Simplicity fd80aa5 installed locally (25 tests passed).
Before the change, selected reactor clean verification passed with 33 Core
tests and an empty Audit phase (`No tests to run`).

## Failure checks in disposable copies

* Removed Audit test sources and resources. Selected clean verification
  passed all 33 Core cases, then failed in Audit Surefire with
  `No tests to run!`.
* Installed Core and deliberately changed the expected version line in
  AuditCliTest. Standalone Audit clean verification failed both version
  assertions (34 run, 2 failures, 0 errors, 0 skipped).

## Reactor

| Maven invocation | Core | Audit callers | Audit CLI | Interchange |
| --- | ---: | ---: | ---: | ---: |
| `-pl lingua-bg-audit -am test` | 33 | 2 | 32 | — |
| `-pl lingua-bg-audit -am clean verify` | 33 | 2 | 32 | — |
| `clean verify` | 33 | 2 | 32 | 254 |

All listed suites passed with zero skips, no empty module test phases and
no environmental failures. A development run filtered to AuditCliTest also
filtered Core, which stopped at its zero-test guard. The unfiltered commands
above exercised both modules.

Audit's runtime path included reactor Core (classes during test, JAR during
verification) and transitive Simplicity, excluding test libraries and POMs.
Class file headers confirmed major 55 for Core production, 69 for Audit,
Interchange and all test classes.

## Standalone and packaged checks

Core clean install passed 33 tests. Standalone Audit clean verification
used the freshly installed Core and passed 2 caller and 32 CLI cases with
no skips. Compared with the initial JAR, only the embedded POM changed.
All ten class files including the module descriptor were byte-identical.
No test classes or fixtures were packaged.

Both packaged launch paths matched the development smoke example exactly
(`: 1`, `bg: 2`, `en: 1` after the heading and blank line), printed only
`bg: 5` after the heading for words.ttl and no metrics for empty input.
Both reported `Unknown format` on stderr for freedict (3) and
`Unknown audit: Optional.empty` for UNKNOWN with a missing file (0).

The caller fixture covers the exported registry, metrics map and metadata.
AuditCliTest covers the existing selection, format and language scenarios
plus the graph identity and legacy outcomes in the delta. The build checks
above cover the reactor delta.
Strict OpenSpec validation passed for this change.
