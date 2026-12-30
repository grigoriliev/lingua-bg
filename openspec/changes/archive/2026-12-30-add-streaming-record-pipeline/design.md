# Design

## Context

See [the proposal](proposal.md) for the use case. At `507553f`, the current callback and iterable interfaces each process one record at a time. [TextRecordWriter](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/TextRecordWriter.java) owns an encoder, a record buffer and a [RecordBudget](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/RecordBudget.java) for the entire iterable call. Calling that writer with a singleton list per callback would reset every diagnostic to record 1 and repeat any format-level initialization.

## Goals / Non-Goals

Preserve the synchronous Java 21 execution model and let the existing reader drive downstream work. Support a whole [ResourceSource.visit](../../../lingua-bg-interchange/src/main/java/eu/ideya/lingua/bg/interchange/ResourceSource.java) as one logical production operation. Keep container ownership and lexical decisions with the caller. This change introduces no scheduling, disk spooling, general workflow engine or new CLI behavior.

## Decisions

### Add a writer subtype and a typed lookup

Keep `ResourceWriter<T>` a functional interface with its current two-argument method. Introduce `StreamingResourceWriter<T> extends ResourceWriter<T>` with one abstract method, `RecordSession<T> open(OutputStream output) throws IOException`. Supply a default iterable implementation that forwards a single iteration to the same session driver used by the pipeline. Opening a session must be independent of earlier calls.

Add `ResourceRegistry.streamingWriter(ResourceFormat<T>)` returning `Optional<StreamingResourceWriter<T>>`. Reuse the exact typed writer lookup, then test for the subtype. Confine any necessary generic cast to that checked boundary. Keep one writer slot and the current descriptor. A custom streaming lambda can first be assigned to a `StreamingResourceWriter<T>` variable and passed to `registerWriter`. No competing registration overload is needed.

An iterable-only writer cannot generally consume a synchronous push source without buffering or a second thread. Return an empty optional for that case. Do not guess whether calling a writer repeatedly is safe.

### Drive the pipeline from a producer

The following proposed signatures describe the public surface in the existing exported package. Each method performing I/O declares `throws IOException`.

| Type | Operation |
| --- | --- |
| `RecordProducer<T>` | `void produce(RecordConsumer<? super T> emit)` |
| `RecordTransform<I,O>` | `void apply(I value, RecordConsumer<? super O> emit)` |
| `RecordTransform<I,O>` | `<R> RecordTransform<I,R> andThen(RecordTransform<O,R> next)` for composition without I/O during construction |
| `RecordPipeline` | `static <T> void run(RecordProducer<T> source, StreamingResourceWriter<T> writer, OutputStream output)` |
| `RecordPipeline` | `static <I,O> void run(RecordProducer<I> source, RecordTransform<I,O> transform, StreamingResourceWriter<O> writer, OutputStream output)` |

For a single TSV input, use the direct overload with the existing reader. Here `input` and `output` are caller-owned streams.

```java
var formats = TextFormats.registry();
var reader = formats.reader(TextFormats.TSV).orElseThrow();
var csv = formats.streamingWriter(TextFormats.CSV).orElseThrow();
RecordPipeline.run(emit -> reader.read(input, emit), csv, output);
```

For multiple payloads, wrap the whole visit. This example writes each nonempty field to a text line. A field that cannot be represented as a line still fails under the target writer's rules.

```java
RecordProducer<DelimitedRow> rows = emit ->
    source.visit(options, (where, bytes) -> reader.read(bytes, emit));
RecordTransform<DelimitedRow, String> fields = (row, emit) -> {
    for (String value : row.fields()) emit.accept(value);
};
RecordTransform<String, String> nonempty = (value, emit) -> {
    if (!value.isEmpty()) emit.accept(value);
};
var text = formats.streamingWriter(TextFormats.TEXT).orElseThrow();
RecordPipeline.run(rows, fields.andThen(nonempty), text, output);
```

The source can capture each immutable location in its visitor when needed. Never retain the borrowed payload stream. The reader resets its counters on each call. Finishing inside the visitor would precede validation of unread content and later members.

Use direct nested callbacks. A transform emits zero records by returning, one by calling the callback once, or several through repeated calls. Each call runs the rest of the chain synchronously. Pass a forwarding callback exposing only acceptance to user code. Callbacks are scoped to the current call and must propagate failures. No queue, intermediate collection or worker thread is needed. The memory bound covers pipeline-owned state, plus the active codec buffers and call stack. Callers remain responsible for any values their own transforms retain.

### Separate finish from close

Use an abstract `RecordSession<T>` implementing `RecordConsumer<T>` and `AutoCloseable`. Final public `accept`, `finish` and `close` methods enforce the [lifecycle](specs/streaming-record-pipeline/spec.md) around protected hooks for writing one record, finalizing encoding and releasing resources. The last two hooks can default to no action. Sessions are sequential and confined to the calling thread.

| Event | Result |
| --- | --- |
| Open succeeds | The session accepts records. |
| Acceptance succeeds | The session remains open. |
| Acceptance or finish throws | The session rejects further acceptance and finish. Cleanup is still required. |
| Finish succeeds | No more records or finalization calls are allowed. |
| First close from any state | Mark closed before running cleanup, even if cleanup fails. Never finalize on close. |
| Later close | Return without repeating cleanup. |

Reject other terminal operations with `IllegalStateException`. The driver opens once inside try-with-resources, invokes the producer and calls finish only after normal return. Java cleanup preserves the primary failure with distinct cleanup errors suppressed. If opening itself fails, the provider releases any partially acquired private resources. The driver never closes or flushes caller streams. Neither finish nor cleanup guarantees rollback of earlier writes.

### Share the existing codec

Move the loop body of `TextRecordWriter.write` into a single-record operation. Allocate one encoder, buffer and budget per session, reusing the existing field accessors and options. Validate and encode a record before writing it and LF. Advance the output number only after that succeeds. Preserve the [built-in output contract](specs/text-and-delimited-formats/spec.md) for the iterable path through the new default method.

Register the session-capable writers in `TextFormats.registry(options)`. Preserve [ordinary lookups and custom registration](specs/resource-interchange/spec.md). Keep the existing module export and runtime dependencies. The pipeline assigns no dictionary IDs, changes no lemma order and performs no implicit normalization or tag conversion.

## Risks / Trade-offs

- **Partial output after an archive or I/O error.** Document that callers should treat the output as incomplete until the entire operation succeeds. Use a test writer with a visible trailer to detect accidental finalization.
- **Legacy writer support varies.** Require the typed capability lookup before input consumption. Keep the existing writer path available to iterable clients.
- **Error positions differ across stages.** Keep the original exception, input payload numbering and session-wide output numbering. Check filtered and expanded examples in tests.
- **A custom transform can retain data or swallow errors.** Document provider obligations and exercise composition with guarded synchronous test doubles.

## Migration Plan

Introduce the additive session API and registry lookup before changing the built-in registrations. Verify ordinary and streaming output against independent byte fixtures. Existing clients need no migration. Applications can adopt the new lookup per writer. Before release, restore the original built-in registrations and iterable loop together if reverting the change. No persisted data or CLI scripts require migration.
