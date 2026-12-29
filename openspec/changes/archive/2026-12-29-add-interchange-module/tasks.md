# Tasks

## 1. Independent Maven module

- [x] 1.1 Add the reactor entry and independent Interchange POM from [the design](design.md). Compare effective POMs for compiler releases and shared plugins. Check the dependency tree for direct Commons CLI, test-only JUnit Jupiter and no Core, Audit, Simplicity or Jena.
- [x] 1.2 Add the named module, public package and a test using a Java record. Configure Surefire to fail on zero tests. Run `mvn -f lingua-bg-interchange/pom.xml clean verify` on JDK 21 and confirm a nonzero test count. In a disposable copy check that both zero tests and a failing assertion fail verification.
- [x] 1.3 Update the module inventory, Java targets and standalone commands in README.md, ARCHITECTURE.md, DEVELOPMENT.md and openspec/config.yaml where applicable. Check the documented build against the standalone POM without installed Lingua-BG artifacts or Simplicity.

## 2. Streaming contracts and registry

- [x] 2.1 Implement and document the typed format, callback, reader and writer interfaces. Prove incremental delivery with a guarded input and single-use sequence. Round-trip the four synthetic Bulgarian values from the [exchange scenarios](specs/resource-interchange/spec.md) with a test-only codec.
- [x] 2.2 Document failure, ownership and sequential-use rules. Inject input, callback and output exceptions. Assert propagation, no further record processing and open caller streams after success and failure.
- [x] 2.3 Implement and document the registry builder, immutable descriptors and typed lookup. Test complementary registration, sorted listing, snapshot isolation, unknown IDs, wrong classes, unsupported directions, invalid IDs and duplicate or conflicting registrations without mutation.
- [x] 2.4 Add a Java client example to the module README. Compile and run it as a separate named module supplying its own record and handlers without access overrides. Verify with `jar --describe-module` that only the namesake package is exported.

## 3. Command-line discovery

- [x] 3.1 Implement the main class and internal command runner with an empty default registry. Test help, empty output and the exact sorted listing with the test registry. Assert both output streams and status for every case.
- [x] 3.2 Cover missing arguments, unknown options, abbreviated options, unsupported commands and extra operands. Check status 2, empty standard output and a usage diagnostic without a stack trace in process tests.
- [x] 3.3 Document classpath and module-path launch examples, supported commands, exit codes and the initially empty format list in the module README. Run both examples against the packaged JAR and compare help and format output.

## 4. Integration verification

- [x] 4.1 Run `mvn -pl lingua-bg-interchange -am clean verify` and confirm neither sibling builds. Run `mvn clean verify` with compatible Simplicity and no installed Core. Confirm three JARs, Core before Audit and passing Core and Interchange suites. Record Audit's empty test phase separately.
- [x] 4.2 Check class file versions with `javap -verbose` against the [Java targets](specs/java-compatibility/spec.md) and inspect JAR contents for leaked tests or fixtures. Confirm the Core-only and Audit-with-prerequisites selections still work. Reinstall Core before standalone Audit verification and run the existing Core and Audit smoke checks in DEVELOPMENT.md.
- [x] 4.3 Verify local installation and deployment to an empty disposable file repository only. Compare installed and deployed files against the [reactor scenarios](specs/maven-reactor-build/spec.md), including the aggregator deployment exclusion.
- [x] 4.4 Review the diff for changes to existing exports, UID encoding, lemma order, persistence, stream ownership and Audit output. Reconcile documentation and scenarios with observed results. Run `openspec validate add-interchange-module --strict` and record any environmental gaps separately.
