# Tasks

## 1. Sentence values and validation

- [x] 1.1 Read `JAVA_STYLE.md` and establish a JDK 21 baseline with `mvn -f lingua-bg-interchange/pom.xml test`. Record existing discovery output and representative extraction settings and digests for regression checks.
- [x] 1.2 Add immutable sentence and row values and row-kind access in the existing exported package. Test defensive copies, exact Unicode spelling, repeated comments, ten named strings, null handling and distinct `1.1` and `1.10` IDs.
- [x] 1.3 Implement shared structural validation. Test initial and internal empty nodes, consecutive words, multiword spans, `Typo=Yes`, forward HEAD references and partial annotation. Reject gaps, overlaps, overflow, invalid row-specific fields, wrong widths and Plus declarations with synthetic fixtures.
- [x] 1.4 Document the model and validation boundary in API docs and `lingua-bg-interchange/README.md`. Compare the accepted and rejected examples with the tests and the linked UD v2 rules.

## 2. Bounded codec and writer sessions

- [x] 2.1 Implement per-payload strict UTF-8 sentence scanning. Test early delivery with withheld input, LF, CRLF, final EOF, extra separators, empty inputs, BOM handling, malformed bytes, misplaced comments and bare CR. Check one-based errors and no partial delivery.
- [x] 2.2 Enforce the sentence byte and nonempty-line budgets incrementally. Test exact and one-over limits with multibyte fields, internal CRLF, stripped BOM, many short comments and a long unterminated line. Verify the reader stops before exhausting an oversized stream.
- [x] 2.3 Implement validated LF output and the CoNLL-U-only factory. Compare session and single-pass iterable bytes, duplicate sentences, empty output, reread equality and immediate final blank lines. Verify invalid fields, unpaired surrogates and exceeded budgets fail before any bytes of that sentence.
- [x] 2.4 Exercise pipeline failures and ownership with injected callback, iterator and stream errors. Assert exception identity, session termination, no flush or close of borrowed streams, no leaked annotation text and independent reuse of registry handlers.
- [x] 2.5 Document framing, budgets and error categories in the module README. Update `lingua-bg-interchange/DEVELOPER_GUIDE.md` in this change with a short Java round-trip example linking to the detailed rules. Run it against the built module on JDK 21 and compare the documented output byte for byte.

## 3. Combined discovery and extraction provenance

- [x] 3.1 Register the handlers in both combined factory overloads and update help. Extend `BuiltInFormatsTest`, `CommandRunnerTest` and `CommandProcessTest` for six sorted identifiers, wrong record classes, exact output and isolated family and custom registries.
- [x] 3.2 Update extraction settings for both codec directions. Independently reconstruct the compact settings and digest. Verify effective byte and BOM options, omission of irrelevant settings, and unchanged baseline digests for all five existing formats.
- [x] 3.3 Test direct extraction through compressed and nested members with repeated names, empty payloads and multiple sentence IDs. Reconcile local input numbering, global output positions, totals, summary privacy and late reader or writer failures in both report modes.
- [x] 3.4 Update root `README.md`, `ARCHITECTURE.md`, `DEVELOPMENT.md`, `openspec/config.yaml` and the module README. Check that the compatibility notice, launch examples, six-format listing and report settings agree with the new tests.

## 4. Profile and CLI extraction

- [x] 4.1 Enable the closed version 1 CoNLL-U reader options and path grammar. Test defaults, lowered limits, unsupported settings, selectors and invalid path steps. Confirm static errors precede input access and file creation.
- [x] 4.2 Build the ordered sentence view and reuse path projection. Compare exact JSON Lines for an entire sentence, repeated comments, mixed row kinds, underscores and individual values. Verify unresolved paths and oversized projected records fail at the expected stages.
- [x] 4.3 Run the same synthetic profile from Java and `extract` on plain and archived input. Compare bytes, settings and counts with and without `--records`. Test concurrent profile reuse, exit codes 0, 1 and 2, diagnostic privacy, report retention and no published data on failure.
- [x] 4.4 Add a constrained-heap check over a generated corpus larger than the heap. Compare incremental counts and output digest with expected values. Document the repeatable command and heap size in `DEVELOPMENT.md`.
- [x] 4.5 Document the profile shape and CLI options in `lingua-bg-interchange/README.md` and link to them from the developer guide. Run the Bulgarian example on JDK 21 against the built module and compare its output and report with the design.

## 5. Integration and compatibility

- [x] 5.1 Run `mvn -f lingua-bg-interchange/pom.xml clean verify` and `mvn -pl lingua-bg-interchange -am clean verify` on JDK 21. Record the test counts and confirm both new and existing suites execute.
- [x] 5.2 Check the packaged CLI on the classpath and module path with all runtime dependencies. Compare help, formats, inspect, list and extract. Compile and run a separate named Java client and verify existing public signatures, module exports, dependencies and class file targets.
- [x] 5.3 Run `mvn clean verify` with compatible Simplicity installed. Follow the Core and Audit smoke checks in `DEVELOPMENT.md`, reinstalling Core before standalone Audit checks. Confirm dictionary compatibility and Audit metrics. Record missing prerequisites and Audit's empty test phase separately from failures.
- [x] 5.4 Match each scenario to its verification evidence and review docs against the final public behavior. Run `openspec validate add-conllu-support --strict` and `openspec validate --all --strict` and record results.
