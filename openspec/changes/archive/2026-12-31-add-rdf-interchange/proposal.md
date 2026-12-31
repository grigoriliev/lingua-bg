# Proposal

## Why

Linguistic resources distributed as RDF carry language tags, typed literals, blank nodes and sometimes named graphs. Interchange currently has no RDF record type. Curators need to extract and exchange those statements without first loading a complete graph or losing repeated assertions.

## What Changes

- **BREAKING** Build and test on JDK 25. Audit and Interchange now require Java 25. Core production retains Java 11 compatibility.
- Add RDF 1.1 Turtle (`ttl`), N-Triples (`nt`) and N-Quads (`nq`) as independent UTF-8 formats with typed Java readers, iterable writers and streaming writers.
- Deliver one statement per parser emission, retaining encounter order, repeated statements, literal lexical forms, language and datatype, document-scoped blank nodes and optional graph names. Refuse lossy writes of named graphs to triple formats.
- Support local archive members, explicit Turtle base IRIs, version 1 profiles, JSON Lines projection through `extract` and statement-level provenance.
- **BREAKING** The combined registry and packaged `formats` listing grow from nine to twelve identifiers. Help changes too. Manual runtime paths must include the new RDF dependencies.

## Capabilities

### New Capabilities

- `rdf-interchange` defines RDF terms, statement boundaries, blank-node scope, parsing, writing, bounds and errors.

### Modified Capabilities

- `java-compatibility` updates production and test targets.
- `maven-reactor-build` updates reactor and standalone checks.
- `resource-interchange` adds all three formats to typed and packaged discovery.
- `resource-profiles` defines RDF reader settings and the statement view for existing path selectors.
- `extraction-provenance` defines RDF configuration identity and statement accounting.

## Impact

At `8d23201`, [Audit](../../../lingua-bg-audit/src/main/java/eu/ideya/lingua/bg/audit/LinguaBGAudit.java) loads Turtle into a Jena model to compute metrics. Keep those semantics and its CLI unchanged. Extend [Interchange](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/BuiltInFormats.java) independently, using Eclipse RDF4J Rio 6.1.0 privately. Keep RDF library types out of the public API. Preserve the exported package, previous signatures, profiles, report schema and non-RDF configuration digests.

Exclude graph materialization, subject grouping, inference, SPARQL, vocabulary-specific interpretation, RDF generation from lexical mappings, remote fetching, TriG, RDF/XML, JSON-LD and RDF 1.2 extensions. Use synthetic fixtures only.
