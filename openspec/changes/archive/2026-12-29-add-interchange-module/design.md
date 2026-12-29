# Design

## Context

See [the proposal](proposal.md) for motivation. At `733056b`, Core's [dictionary importer](../../../lingua-bg-core/src/main/java/eu/ideya/lingua/bg/core/BgDictionary.java#L878) assigns local IDs and closes its input. [Audit](../../../lingua-bg-audit/src/main/java/eu/ideya/lingua/bg/audit/LinguaBGAudit.java#L127) loads a Turtle file into a Jena model. Neither lifecycle fits a caller reading multiple members from a single archive stream.

## Goals / Non-Goals

A downstream Java module should be able to supply a record type and exchange records using only the exported API. A command-line user should be able to discover exactly what the packaged application can read and write.

This change stops at the byte stream boundary. It defines no storage schema, lexical identity rule, source licence policy or file discovery mechanism. The synthetic test codec remains in test sources. There are no production data files.

## Decisions

### Keep a third independent JAR

Use `eu.ideya.lingua.bg:lingua-bg-interchange:0.1.0-SNAPSHOT` with its own POM, UTF-8, Java 21 production and test releases and the repository's shared plugin versions. Reuse Core's JUnit Jupiter and Surefire settings, including failure on zero tests. Declare Commons CLI directly at Audit's version.

Export only `eu.ideya.lingua.bg.interchange` from the module of the same name. Require `org.apache.commons.cli` without exposing its types to clients. Keep command dispatch in an unexported package. One JAR keeps the first release simple at the cost of a CLI dependency for module-path consumers.

Putting the API in Core would couple its evolution to Java 11. Reusing Audit would bring Jena and its model lifecycle into every reader. Keep both dependency graphs unchanged and leave future Core mappings to adapters.

### Use typed callbacks and single-pass input

Proposed public signatures, with one public type per file.

```java
public record ResourceFormat<T>(String id, Class<T> recordType) {}

public interface RecordConsumer<T> {
    void accept(T record) throws IOException;
}

public interface ResourceReader<T> {
    void read(InputStream input, RecordConsumer<? super T> sink) throws IOException;
}

public interface ResourceWriter<T> {
    void write(Iterable<? extends T> records, OutputStream output) throws IOException;
}
```

A bounded synchronous call keeps checked I/O failures visible and avoids a lazy stream that can escape its input's lifetime. Writers can consume a single-use iterable without building a list. A future direct reader-to-writer pipeline may need a separate writer session. This release has no conversion command.

Handlers borrow streams for the duration of a call. They must finish their own encoding buffers before returning, leave the underlying stream open and retain no callbacks or streams. The caller owns final flushing and closing. A handler stops at the first failure and propagates it. Callers must treat partial output as incomplete. A future archive layer will manage member boundaries and read-ahead.

Process records sequentially on the calling thread. Handlers need no concurrent-use guarantee. Preserve encounter order, repeated records and original values in the test codec. In particular, keep `и`, `ѝ` and combining accents distinct. No implicit normalization, lemma grouping, UID conversion or allocation of Core IDs occurs here.

### Resolve each direction explicitly

Use a `ResourceRegistry` builder with typed `registerReader` and `registerWriter` operations accepting a format and matching handler. Build immutable snapshots. Keep the builder confined to one thread. Shared snapshots permit concurrent lookup but provide no synchronization for handlers.

Index by exact identifier and check the class token before accepting a complementary registration or returning a typed handler. Reject invalid or conflicting registrations before mutation. Keep any generic cast local to the checked lookup. Expose `Optional` results and a sorted, immutable list of descriptors with identifier, record class and read/write flags. The token describes a concrete record class. Wrap parameterized payloads in a record when necessary.

This follows Audit's explicit registration pattern while allowing callers to construct independent registries. Automatic classpath scanning or service discovery would add ordering and collision rules before any external providers exist.

### Keep the packaged command small

Expose `eu.ideya.lingua.bg.interchange.LinguaBGInterchange` as the Java main class. Use an internal runner accepting arguments, a registry and output streams and returning a status. Only the main method can exit the process. Select the empty built-in snapshot for production and inject populated registries in tests. Render the [specified output](specs/resource-interchange/spec.md) from the registry. Reject extra arguments and option abbreviations. Document classpath and module-path launch commands without requiring an installed launcher.

## Risks / Trade-offs

- **An empty format list can look like a broken installation.** Explain the initial scope in help and the README. Keep standard output suitable for scripts.
- **A generic API can overfit synthetic examples.** Exercise a client-defined record and different read/write capabilities. Review the API against the first production reader before expanding it.
- **Third-party handlers can violate ownership or buffer entire inputs.** Document provider obligations and provide tests with guarded streams and single-use iterables for future readers.
- **A third artifact changes build inventories.** Check all three outputs in a disposable local repository and confirm the aggregator remains excluded from deployment.

## Migration Plan

Add the module and reactor entry together. Existing callers need no changes. Verify the standalone and reactor builds and packaged entry point before adoption. Before release, rollback consists of removing the new module, reactor entry and associated documentation updates together. No stored data requires migration.
