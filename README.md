# Lingua-BG
A Java library designed to represent and manage linguistic data for the Bulgarian language.

Use [Core](lingua-bg-core/README.md) to encode Bulgarian morphology, group inflected forms under lemmas, search dictionaries and exchange linguistic data. Use [Audit](lingua-bg-audit/pom.xml) to count RDF labels by language in a local Turtle file. Supply your own data. This repository ships neither a dictionary corpus nor a hosted service.

Use JDK 17 for development and testing. Core supports Java 11 and later. Audit requires Java 17 or later.

Install the compatible Simplicity snapshot, then run `mvn clean verify` at the repository root to build Core and Audit together. Start with the [build and smoke checks](DEVELOPMENT.md).

- [Architecture and history](ARCHITECTURE.md) explains the module split, exported APIs, formats and known limits.
- [Dictionary lookup](openspec/specs/dictionary-lookup/spec.md) and [RDF label auditing](openspec/specs/rdf-label-audit/spec.md) describe selected observable behavior.
- [Agent instructions](AGENTS.md) cover the OpenSpec workflow for future changes.
