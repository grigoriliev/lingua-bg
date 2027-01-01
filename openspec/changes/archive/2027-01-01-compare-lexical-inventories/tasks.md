# Tasks

## 1. Reviewed inputs

- [x] 1.1 Read JAVA_STYLE.md and extend Audit collection fixtures with the roadmap ZIP pair, mirror, later edition and TSV/XML roles. Verify existing A4 and P1 tests on JDK 25 with `mvn -pl lingua-bg-audit -am clean verify` after installing compatible Simplicity.
- [x] 1.2 Add per-input inventory admission to ReviewBindings. Test pin, path, language, identity and selector failures, including strict multi-target width and single-column selection from a wider TSV.
- [x] 1.3 Bind attribution and field-specific grants for both modes. Test later denial before earlier missing data, annotation-only permissions, identical bytes under separate reviews and example refusal without fallback. Document the operation matrix in the Audit README.

## 2. Classification and inventories

- [x] 2.1 Share raw candidate classification and Core grouping with StressCounts and Comparison. Verify existing stress totals, malformed reviews and directional findings remain identical on A3 and A4 fixtures.
- [x] 2.2 Connect ArtifactPass, WordInput and summary projections for all four formats. Test duplicate archive members, per-payload headers, ignored flags, independent XML arrays, late parse errors, selection failures and final digest drift.
- [x] 2.3 Build bounded EXACT and CORE sets per input and role. Assert raw whitespace, accent variants, duplicate occurrences, all unmarked input, every exclusion and checked membership and UTF-8 limits. Document how this population differs from P1 exact spellings.
- [x] 2.4 Implement the five diagnostic groupings and optional representative pairs. Test the finite script map, category isolation, record reordering, example support IDs and absence of strings or record links in aggregate output. Publish the rules and examples in the Audit README.

## 3. Source and family comparisons

- [x] 3.1 Compute both rules for each unordered source pair. Verify the roadmap sizes, 2/8 and 4/6 fractions, reversed sides, empty sets, MISSING_ROLE and single-input results against independently enumerated sets.
- [x] 3.2 Compute ordered additions and known family unions. Check credits and notices, zero gain for a mirror, later edition gains, unknown families, family ratios and the effect of reordering sources. Document additions versus pairwise differences.
- [x] 3.3 Enforce checked counters and pair budgets across both levels. Test exact limits and one over, including many empty inputs, overflow and repeated keys under constrained heap. Add the reproducible heap check to DEVELOPMENT.md.

## 4. Java and CLI contracts

- [x] 4.1 Add immutable LexicalInventoryComparison results, options, limits, checked failures and bounded JSON encoding. Verify concurrent independence, borrowed collection streams, cleanup on failure, encoded size limits and safe codes without leaked data.
- [x] 4.2 Dispatch inventory and test both modes with golden UTF-8 output, stable ordering, invalid arguments, late failures and exit codes. Verify the existing profile, compare, stress, source and Turtle branches.
- [x] 4.3 Extend the packaged caller and example generator. Publish runnable Java and CLI examples with output fields, failure behavior and budgets in the Audit README. Update README.md, ARCHITECTURE.md, ROADMAP.md and DEVELOPMENT.md to link the verified examples.

## 5. Integration and compatibility

- [x] 5.1 On JDK 25 run `mvn clean verify` and `mvn install` at the root, then `mvn -f lingua-bg-core/pom.xml clean install`, `mvn -f lingua-bg-interchange/pom.xml clean install` and `mvn -f lingua-bg-audit/pom.xml clean verify`. Record test counts, empty phases and environmental failures separately.
- [x] 5.2 Regenerate runtime paths and run the documented inventory examples and refusal cases on classpath and module path. Compare Java and CLI results and repeat the offline, stress, projection, feature, comparison, heap and Turtle checks in DEVELOPMENT.md, including `bg: 5`.
- [x] 5.3 Review JPMS exports, signatures, Java targets, resource ownership and unchanged Core dictionary and Interchange contracts. Record scenario evidence in verification.md, reconcile the diff with the delta and run `openspec validate compare-lexical-inventories --strict`.

## Workflow follow-up

- Review the verified change before syncing and archiving. Check the resulting specs with `openspec validate --all --strict` and `openspec doctor`.
