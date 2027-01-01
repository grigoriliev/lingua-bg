# Verification

JBR 25.0.5.1 and Maven 3.9.9, with Simplicity fd80aa5 installed from a
temporary copy of the sibling checkout. Simplicity passed 25 tests.

## Source and evidence checks

- Draft 2020-12 validation accepted the Python fixture and rejected 13
  invalid variants covering paths, pins, fields and encoding. Independent SHA-256 checks matched
  both artifacts, reviews and profiles. The existing M0 examples are unchanged.
- SourceCollectionTest covers strict loading, order, borrowed streams,
  independent sides, immutable lists and local path rules. ReviewBindingsTest
  checks separate releases, changed metadata, default and explicit options
  and independent M0 refusals with a missing first artifact and no destination.
- VerificationTest checks all digests precede traversal, duplicate nested
  occurrences, compression, empty files, late corruption, skipped-entry
  limits, concurrent relocation, changed bytes and mutation during the run.
  A separate 24 MiB Java heap run verified 41943040 bytes of generated plain
  input. The verified event agreed with sha256sum on
  `a1fde4d201c91a880700f22adb3de5cf17d3e73db0c002fd7cbc721b17571f66`.
- Injected write, close and readback failures for inventory, report and
  staged receipt produced OUTPUT_IO and no valid completion. Rechecks failed
  for missing, mixed and truncated files and for a changed terminal status
  even with a recomputed report digest. The tests inspect retained files and
  bounded exceptions for private data, causes and suppressed exceptions.
- Audit keeps one export and requires Interchange privately. JDK 27 javap
  inspected the JDK 25 output because JBR lacks javap. No new public signature
  exposes Gson or Interchange. Class headers gave major 55 for Core production
  and 69 for both other modules and all tests. No changes to Core UIDs,
  lexeme ordering, serialization or Interchange formats.

## Environment and negative controls

The shell defaulted to Java 21. Python lacked jsonschema, so the local
networknt validator ran with Draft 2020-12. Maven warned about filename-based
RDF4J modules and its Guava use of Unsafe. An early focused test filter
selected zero Core tests and triggered the expected guard. Including tests
from both prerequisites fixed that invocation. Disposable standalone Audit
builds failed as expected with no tests and with a deliberate failing assertion.
The first duplicate-name ZIP fixture reused a local header offset. Correcting
the fixture preserved both occurrences without weakening archive validation.
After an interruption cleared temporary build state, the remaining checks
used fresh isolated copies of the Maven cache.

## Maven matrix

| Offline Maven invocation | Core | Interchange | Audit |
| --- | ---: | ---: | ---: |
| `clean verify` without installed project artifacts | 33 | 254 | 79 |
| `-pl lingua-bg-audit -am clean verify` with stale snapshots | 33 | 254 | 79 |
| `-pl lingua-bg-core clean verify` | 33 | — | — |
| `-pl lingua-bg-interchange -am clean verify` | — | 254 | — |
| `-f lingua-bg-interchange/pom.xml clean verify` | — | 254 | — |
| `-f lingua-bg-core/pom.xml clean install` | 33 | — | — |
| `-f lingua-bg-interchange/pom.xml clean install` | — | 254 | — |
| `-f lingua-bg-audit/pom.xml clean verify` | — | — | 79 |

All selected JAR modules ran tests with zero failures, errors or skips.
The aggregator has no test phase. The independent Interchange checks ran
without Simplicity or installed Lingua-BG artifacts. The full reactor and
standalone builds ran in separate copies with matching sources. The full
reactor left the isolated project artifact directory absent. With stale
snapshots marked in the cache, runtime-path.txt selected both current
reactor JARs. Production JARs excluded test classes and caller fixtures.
Both schemas were present in Audit.

## Packaged replay

- Compared the generated runtime path against the JAR entries from Maven
  dependency:build-classpath. Module resolution showed one SLF4J provider
  (Log4j) alongside Jena and Rio. On the classpath and module path, independent
  hashes matched all 74 software entries in order. Exploded launches reported
  UNPACKAGED. Both configuration vectors matched independent JSON hashing.
- Both launch paths produced VERIFIED, independent attempts and identical
  363-byte inventories matching the guide despite relocation and changes to
  an unrelated file. The four documented Java callers and the external caller
  fixture passed on both paths. Recheck returned 2 payloads and rejected a
  modified report. Changing the plain artifact yielded DIGEST_MISMATCH.
- A missing first artifact and unresolved later review produced REVIEW_REQUIRED
  with no run directory. Corrupt compressed data in a skipped ZIP member
  produced SELECTION_FAILED on both paths. Only inventory and failed report
  remained, without private words, member names, paths, credit or notices.
  The CLI checks compared status and both output channels.
- The packaged M0 validate and explain outputs matched the guide. Legacy
  help and version agreed across launches. Turtle counts were 1 untagged,
  2 Bulgarian and 1 English. The roadmap fixture yielded 5 Bulgarian labels.
  The empty graph, unsupported format and unknown audit smokes also passed.
