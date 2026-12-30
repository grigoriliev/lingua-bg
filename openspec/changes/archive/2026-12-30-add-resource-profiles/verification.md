# Verification

Local main at b7afb2d includes Extraction.run, ExtractionRun and version 1 reports
with the matching extraction-provenance specification. On Debian JDK 21.0.13.1
and Maven 3.9.9, the baseline Interchange test phase passed all 151 tests.

## Verification after implementation

The default Java 21 installation had no javac and failed compilation after
the baseline run used existing classes. Clean verification used the matching
Debian JDK 21 package extracted in a temporary directory. The Java 11 checks
used a temporary Debian OpenJDK 11.0.24 runtime.

- `mvn -f lingua-bg-interchange/pom.xml clean verify` and
  `mvn -pl lingua-bg-interchange -am clean verify` each passed 174 tests.
  `mvn clean verify` passed 33 Core and 174 Interchange tests. No failures,
  errors or skips. Audit reported no tests.
- A standalone Core clean install into a temporary copy of the Maven repository
  preceded standalone Audit clean verification. The local Simplicity snapshot
  worked with the packaged Core consumer on both classpath and module path
  under Java 11 and 21, including duplicate detection, lemma order and labels.
  The Core suite also checked UID and snapshot compatibility. Both Audit
  launches returned the expected rdf.labels counts of 1 untagged, 2 bg and
  1 en. Empty input gave only the heading and blank line. freedict exited 3.
- Production class and descriptor majors were 55 for Core and 65 for Audit
  and Interchange. No POM or module descriptor changes. Compared javap public
  listings for existing exported types with a fresh compile of b7afb2d.
- The packaged classpath and module-path launchers agreed on help, five
  formats, XZ inspection and listing. The README ZIP command and named and
  classpath Java clients gave the exact LF-terminated Bulgarian line and
  counts 1, 2, 2, 1, 1. CLI record detail retained the configuration digest
  and used a different run id. The named registration, Table, Transfer and
  Combine examples and the guide converters and Trace also matched.
- ProfileHeapCheck ran under 32 MiB, verified 40000 generated records against
  a separately computed digest, then reported LIMIT at WRITE with no accepted
  output for a repeated 16 MiB projection.

## Scenario coverage

- ResourceProfileTest checks strict JSON boundaries, validation, ownership,
  applicable options and the README fixture. ProfileCommandTest rejects
  invalid content even with a missing resource and checks destination safety.
- ProfileProjectionTest exercises each mapping family, per-visit header
  handling, literal values, JSON framing and partial failure counts.
  ProfileRunTest covers nested duplicates, traversal limits, concurrency,
  declarations, digest equivalence, privacy and error stages.
- ReportCheck reconciles version 1 events. ExtractionFailureTest covers
  unchanged public transform state, report failure and cleanup suppression.
  ProfileCommandTest compares summary and records with Java. ExtractCommandTest
  injects publication races and storage failures after a successful report.
  CommandProcessTest and CommandRunnerTest exercise discovery and usage.

The existing 16 MiB probes returned 100000 for the pipeline, 32000 twice
for JSON and 32000 each for SUMMARY and RECORDS extraction.
`openspec validate add-resource-profiles --strict` passed.
`openspec validate --all --strict` passed all 13 items. `openspec doctor`
reported a healthy root and `git diff --check` passed.
