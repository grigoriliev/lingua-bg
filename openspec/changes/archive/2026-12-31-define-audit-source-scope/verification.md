# Verification

JBR 25.0.5.1, Maven 3.9.9, sibling Simplicity fd80aa5 (25 tests passed).
The legacy baseline at 4dfec09 passed 33 Core and 34 Audit tests before
CLI edits. All inputs for the new capability were synthetic.

## Acceptance matrix

| Scenario | Evidence |
| --- | --- |
| Reviewed, unsupported, invalid | SourceManifestTest loads the four fixtures, verifies both bounds, strict tokens and Unicode, rejects duplicate names and checks borrowed inputs on success and failure. Draft 2020-12 validation agreed on all four examples. Another 19 synthetic changes checked schema and validation outcomes including missing decisions, blank review and unresolved layer. |
| Identity and ancestry | SourceModelTest and SourceManifestTest distinguish two releases sharing a digest, separate reviews, unknown ancestry and two parents including an uncertain merge. They check defensive copies and reject self-links. |
| Review and independent operations | ScopeValidatorTest checks all seven grants, denials and omissions, review and layer prerequisites, exact language and identity, operation-specific field limits and concurrent decisions. |
| Obligations and reuse | ScopeValidatorTest checks saved sharing requires retention, export and redistribution, rejects either missing channel and verifies field uses against the exact manifest and request. Preflight takes no writer or destination handle. |
| Restricted inventory | ScopeInventoryTest verifies refusal before iteration, lazy language filtering, deterministic values and split partitions across permutations. The result uses a fresh tree built in lexical order because the original tree's split boundaries depended on insertion order. |
| Failure privacy | The same suite captures console streams, watches a temporary directory for creation and checks late failures and limit errors for causes, suppression and stack traces. A separate JDK 25 run under strace with JVM performance data disabled recorded no file creation or writes during either failure. There is no report or scratch output channel. |
| Inspection | SourceCommandTest checks both launch paths for the design example, blocked processing, unresolved review, malformed, missing and unsupported inputs and bad arguments. File traces of both verbs showed no artifact open. AuditCallerTest and AuditCliTest cover the pre-existing API and RDF behavior. |

## Development environment

The default JVM was 21. All builds and consumer runs used JBR 25.
Python lacked venv support and jsonschema. Debian validator packages were
extracted under /tmp after sandbox DNS restrictions prevented the first
download. Process tracing also required running outside the sandbox.
An initial focused test filter selected no Core tests and triggered its
zero-test guard. Including DictionaryTest resolved that development run.
A first packaged CLI check used the old baseline JAR and failed. Rebuilding
the JAR before running the guide commands resolved it.

## Reactor

| JDK 25 Maven invocation | Core | Audit | Interchange |
| --- | ---: | ---: | ---: |
| `-pl lingua-bg-audit -am clean verify` | 33 | 61 | — |
| `clean verify` | 33 | 61 | 254 |

Zero failures, errors, skips or empty module test phases. The first selected
run passed 60 Audit tests. The final selected run used a separate copy of the
same POMs and sources to include the new partition regression while the full
reactor ran in the checkout.

Class headers confirmed major 55 for Core production and 69 for both other
modules and all tests. The JBR distribution lacks javap, so JDK 27 javap
inspected the compiled descriptors and public signatures. Audit has a single
unchanged export, no opens and a private Gson requirement with no public Gson
types. Its runtime path included Gson 2.15.0, Commons CLI 1.11.0, Jena 6.4.0,
reactor Core and Simplicity. The only added Maven dependency was Gson.
No new reactor edges, Core or Interchange changes.

## Standalone and packaged checks

Core clean install passed 33 tests. Standalone Audit clean verification
resolved that installed snapshot and passed 61 tests (34 legacy and 27 new).
No skips, empty phases, failures or errors in these builds.

The JAR contained byte-identical copies of the schema and four examples
and excluded test classes and Turtle fixtures. Classpath and named-module
clients ran the legacy caller and both guide examples against the JAR.
The reviewed digest, credit, notice, `[дом, книга]` and `EVIDENCE_FORBIDDEN`
matched the guide. Both packaged CLI pairs matched the documented output
with empty stderr. Both paths passed help, version and Turtle smoke checks,
including the multilingual counts 1/2/1 and the sole metric `bg: 5` for
words.ttl. Existing unscoped calls and actual file binding remain outside
the source declaration contract.

Strict change and project validation passed. OpenSpec doctor found a valid root.
