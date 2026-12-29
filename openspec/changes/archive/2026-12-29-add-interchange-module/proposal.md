# Proposal

## Why

Bulgarian lexical resources arrive as word lists, annotated corpora and dictionaries in different containers. Core imports its own dictionary representation and Audit loads local Turtle graphs, so developers need a common way to add readers and writers without forcing every source into either model.

## What Changes

- Add `lingua-bg-interchange` as a Java 21 library and command-line entry point in the Maven reactor.
- Give Java callers typed, incremental reader and writer contracts with explicit stream ownership and a registry that distinguishes input from output support.
- Provide help and a `formats` command backed by that registry. Start with an empty built-in registry and demonstrate both directions with synthetic test fixtures.
- Leave archive handling, production formats, source profiles, conversion commands, harmonization and RDF generation to later changes.

## Capabilities

### New Capabilities

- `resource-interchange` defines the public Java API, capability discovery and CLI behavior.

### Modified Capabilities

- `maven-reactor-build` covers the third independent JAR, selected builds, plugin alignment, test discovery, installation and deployment.
- `java-compatibility` adds the Interchange runtime target and extends the test baseline to all three modules.

## Impact

At `733056b`, the [root POM](../../../pom.xml) aggregates Core and Audit without parent inheritance. Developers running the full build will get a third JAR and test suite. Build or release scripts that enumerate exactly two artifacts may need updates. No such external consumers are known from this checkout.

Java clients and command-line users gain a separate entry point. Interchange will declare Commons CLI directly and JUnit Jupiter for tests. Existing Core and Audit callers keep their Java versions, dependencies, public APIs, dictionary formats and CLI behavior. No migration of existing data or tools is required.
